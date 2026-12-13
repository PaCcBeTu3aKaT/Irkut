package irkut.vulkan;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.nio.ByteOrder;
import java.nio.file.*;
import java.util.*;
import static java.lang.foreign.ValueLayout.*;

public final class VulkanWorker implements AutoCloseable {
    private static final MemorySegment NIL = MemorySegment.NULL;
    private static final int API_11 = 4198400;
    private static final int MAX_PIXELS = 4194304;
    private static final int STORAGE = 7, COMPUTE_STAGE = 32;
    private final Arena arena = Arena.ofConfined();
    private final SymbolLookup symbols;
    private final Linker linker = Linker.nativeLinker();
    private final Map<String, MethodHandle> functions = new HashMap<>();
    private final Deque<Runnable> cleanup = new ArrayDeque<>();
    private MemorySegment instance;

    private VulkanWorker() {
        if (ADDRESS.byteSize() != 8 || ByteOrder.nativeOrder() != ByteOrder.LITTLE_ENDIAN
                || !Set.of("amd64", "x86_64").contains(System.getProperty("os.arch")))
            throw new IllegalStateException("Unsupported Vulkan ABI: x86-64 little endian required");
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        String library;
        if (os.startsWith("windows")) library = "vulkan-1.dll";
        else if (os.startsWith("linux")) library = "libvulkan.so.1";
        else throw new IllegalStateException("Unsupported Vulkan platform");
        symbols = SymbolLookup.libraryLookup(library, arena);
    }

    private static MemoryLayout layout(Object value) {
        return switch (value) {
            case MemorySegment ignored -> ADDRESS;
            case Integer ignored -> JAVA_INT;
            case Long ignored -> JAVA_LONG;
            default -> throw new IllegalArgumentException("Unsupported argument type");
        };
    }
    private Object invoke(String name, boolean returnsInt, Object... args) {
        try {
            MethodHandle handle = functions.get(name);
            if (handle == null) {
                MemoryLayout[] layouts = Arrays.stream(args).map(VulkanWorker::layout).toArray(MemoryLayout[]::new);
                FunctionDescriptor descriptor = returnsInt ? FunctionDescriptor.of(JAVA_INT, layouts) : FunctionDescriptor.ofVoid(layouts);
                handle = linker.downcallHandle(symbols.find(name).orElseThrow(() -> new IllegalStateException("Missing Vulkan symbol: " + name)), descriptor);
                functions.put(name, handle);
            }
            return handle.invokeWithArguments(args);
        } catch (RuntimeException | Error e) { throw e; }
        catch (Throwable e) { throw new IllegalStateException(name, e); }
    }
    private void check(String name, Object... args) {
        int result = (Integer) invoke(name, true, args);
        if (result != 0) throw new IllegalStateException(name + ": " + result);
    }
    private void call(String name, Object... args) { invoke(name, false, args); }
    private MemorySegment mem(long size) { return arena.allocate(size, 8); }
    private MemorySegment struct(long size, int type) { var s = mem(size); i(s, 0, type); return s; }
    private static void i(MemorySegment s, long o, int v) { s.set(JAVA_INT, o, v); }
    private static int i(MemorySegment s, long o) { return s.get(JAVA_INT, o); }
    private static void l(MemorySegment s, long o, long v) { s.set(JAVA_LONG, o, v); }
    private static long l(MemorySegment s, long o) { return s.get(JAVA_LONG, o); }
    private static void p(MemorySegment s, long o, MemorySegment v) { s.set(ADDRESS, o, v); }
    private static MemorySegment p(MemorySegment s, long o) { return s.get(ADDRESS, o); }
    private MemorySegment ref(MemorySegment v) { var s = mem(8); p(s, 0, v); return s; }
    private MemorySegment make(String name, MemorySegment parent, MemorySegment info, String destroy) {
        var out = mem(8); check(name, parent, info, NIL, out); var handle = p(out, 0);
        if (destroy != null) cleanup.push(() -> call(destroy, parent, handle, NIL));
        return handle;
    }
    private void init() {
        var app = struct(48, 0); p(app, 16, arena.allocateFrom("Irkut Vulkan")); i(app, 44, API_11);
        var info = struct(64, 1); p(info, 24, app);
        var out = mem(8); check("vkCreateInstance", info, NIL, out); instance = p(out, 0);
        cleanup.push(() -> call("vkDestroyInstance", instance, NIL));
    }
    private record Device(int index, MemorySegment handle, MemorySegment properties, int family) {}
    private List<Device> devices() {
        var count = mem(4); check("vkEnumeratePhysicalDevices", instance, count, NIL);
        int n = i(count, 0); if (n < 0 || n > 64) throw new IllegalStateException("Too many devices");
        if (n == 0) return List.of();
        var handles = mem(n * 8L); check("vkEnumeratePhysicalDevices", instance, count, handles);
        var list = new ArrayList<Device>();
        for (int j = 0; j < i(count, 0); j++) {
            var physical = p(handles, j * 8L); var properties = mem(824);
            call("vkGetPhysicalDeviceProperties", physical, properties);
            if (Integer.compareUnsigned(i(properties, 0), API_11) < 0) continue;
            var qcount = mem(4); call("vkGetPhysicalDeviceQueueFamilyProperties", physical, qcount, NIL);
            int qn = i(qcount, 0); if (qn <= 0 || qn > 1024) continue;
            var qs = mem(qn * 24L); call("vkGetPhysicalDeviceQueueFamilyProperties", physical, qcount, qs);
            for (int q = 0; q < i(qcount, 0); q++) {
                if ((i(qs, q * 24L) & 3) == 3 && i(qs, q * 24L + 4) != 0) {
                    list.add(new Device(j, physical, properties, q)); break;
                }
            }
        }
        return list;
    }
    private void list() {
        for (var d : devices()) {
            var pr = d.properties(); byte[] name = pr.asSlice(20, 256).toArray(JAVA_BYTE);
            int length = 0; while (length < name.length && name[length] != 0) length++;
            System.out.printf(Locale.ROOT, "%d\t%s\t%s\t%s\t%s\t%s%n", d.index(),
                    Integer.toUnsignedString(i(pr,16)), Integer.toUnsignedString(i(pr,0)),
                    Integer.toUnsignedString(i(pr,8)), Integer.toUnsignedString(i(pr,12)),
                    HexFormat.of().formatHex(name, 0, length));
        }
    }
    private void compute(int index, boolean hardware, int count, int mode, Path input, Path output) throws Exception {
        long bytes = count * 4L;
        if (Files.size(input) != bytes) throw new IllegalArgumentException("Input size");
        byte[] source;
        try (var stream = Files.newInputStream(input)) { source = stream.readNBytes((int)bytes + 1); }
        if (source.length != bytes) throw new IllegalArgumentException("Input size changed");
        var chosen = devices().stream().filter(d -> d.index() == index).findFirst().orElseThrow(() -> new IllegalStateException("No compatible device at index"));
        var props = chosen.properties(); int type = i(props, 16);
        if (hardware && type != 1 && type != 2) throw new IllegalStateException("GPU required");
        int groups = (count + 63) / 64;
        int gx = (int)Math.min(groups, Integer.toUnsignedLong(i(props,516)));
        if (gx <= 0) throw new IllegalStateException("Device limits");
        int gy = (groups + gx - 1) / gx;
        if (gy > Integer.toUnsignedLong(i(props,520)) || bytes > Integer.toUnsignedLong(i(props,324))) throw new IllegalStateException("Device limits");
        var priority = mem(4); priority.set(JAVA_FLOAT, 0, 1f);
        var qi = struct(40,2); i(qi,20,chosen.family()); i(qi,24,1); p(qi,32,priority);
        var di = struct(72,3); i(di,20,1); p(di,24,qi);
        var device = make("vkCreateDevice", chosen.handle(), di, null);
        cleanup.push(() -> call("vkDestroyDevice", device, NIL));
        var queueOut = mem(8); call("vkGetDeviceQueue",device,chosen.family(),0,queueOut); var queue = p(queueOut,0);
        var poolInfo = struct(24,39); i(poolInfo,20,chosen.family()); var pool = make("vkCreateCommandPool",device,poolInfo,"vkDestroyCommandPool");
        var commandInfo = struct(32,40); p(commandInfo,16,pool); i(commandInfo,28,1);
        var cmdOut = mem(8); check("vkAllocateCommandBuffers",device,commandInfo,cmdOut); var cmd = p(cmdOut,0);
        var bufferInfo = struct(56,12); l(bufferInfo,24,bytes); i(bufferInfo,32,32);
        var buffer = make("vkCreateBuffer",device,bufferInfo,null);
        cleanup.push(() -> call("vkDestroyBuffer",device,buffer,NIL));
        MemorySegment memory = NIL;
        try {
            var req = mem(24); call("vkGetBufferMemoryRequirements",device,buffer,req);
            var memoryProps = mem(520); call("vkGetPhysicalDeviceMemoryProperties",chosen.handle(),memoryProps);
            int memoryType = -1, bits = i(req,16), n = i(memoryProps,0);
            if (n < 0 || n > 32) throw new IllegalStateException("Memory type count");
            for(int j=0;j<n;j++) if ((bits & (1<<j)) != 0 && (i(memoryProps,4+j*8L)&6)==6) {memoryType=j;break;}
            long allocation=l(req,0); if (memoryType<0 || allocation<bytes || allocation>268435456L) throw new IllegalStateException("Memory budget or type");
            var ai=struct(32,5); l(ai,16,allocation); i(ai,24,memoryType);
            memory=make("vkAllocateMemory",device,ai,null);
            var allocatedMemory=memory;
            var destroyBuffer=cleanup.pop();
            cleanup.push(()->call("vkFreeMemory",device,allocatedMemory,NIL));
            cleanup.push(destroyBuffer);
            check("vkBindBufferMemory",device,buffer,memory,0L);
            var map=mem(8); check("vkMapMemory",device,memory,0L,bytes,0,map);
            try { MemorySegment.copy(MemorySegment.ofArray(source),0,p(map,0).reinterpret(bytes),0,bytes); }
            finally { call("vkUnmapMemory",device,memory); }
            var binding=mem(24); i(binding,4,STORAGE); i(binding,8,1); i(binding,12,COMPUTE_STAGE);
            var dl=struct(32,32); i(dl,20,1); p(dl,24,binding);
            var descriptorLayout=make("vkCreateDescriptorSetLayout",device,dl,"vkDestroyDescriptorSetLayout");
            var range=mem(12); i(range,0,COMPUTE_STAGE); i(range,8,8);
            var pl=struct(48,30); i(pl,20,1); p(pl,24,ref(descriptorLayout)); i(pl,32,1); p(pl,40,range);
            var pipelineLayout=make("vkCreatePipelineLayout",device,pl,"vkDestroyPipelineLayout");
            byte[] code; try (var shader=VulkanWorker.class.getResourceAsStream("/image.comp.spv")) { code=Objects.requireNonNull(shader).readAllBytes(); }
            var spv=mem(code.length); MemorySegment.copy(MemorySegment.ofArray(code),0,spv,0,code.length);
            var si=struct(40,16); l(si,24,code.length); p(si,32,spv);
            var shader=make("vkCreateShaderModule",device,si,"vkDestroyShaderModule");
            var pc=struct(96,29); i(pc,24,18); i(pc,44,COMPUTE_STAGE); p(pc,48,shader); p(pc,56,arena.allocateFrom("main")); p(pc,72,pipelineLayout);
            var pipelineOut=mem(8); check("vkCreateComputePipelines",device,NIL,1,pc,NIL,pipelineOut); var pipeline=p(pipelineOut,0);
            cleanup.push(()->call("vkDestroyPipeline",device,pipeline,NIL));
            var ps=mem(8); i(ps,0,STORAGE); i(ps,4,1);
            var dp=struct(40,33); i(dp,20,1); i(dp,24,1); p(dp,32,ps);
            var descriptorPool=make("vkCreateDescriptorPool",device,dp,"vkDestroyDescriptorPool");
            var da=struct(40,34); p(da,16,descriptorPool); i(da,24,1); p(da,32,ref(descriptorLayout));
            var setOut=mem(8); check("vkAllocateDescriptorSets",device,da,setOut); var set=p(setOut,0);
            var bi=mem(24); p(bi,0,buffer); l(bi,16,bytes);
            var write=struct(64,35); p(write,16,set); i(write,32,1); i(write,36,STORAGE); p(write,48,bi);
            call("vkUpdateDescriptorSets",device,1,write,0,NIL);
            var begin=struct(32,42); i(begin,16,1); check("vkBeginCommandBuffer",cmd,begin);
            call("vkCmdBindPipeline",cmd,1,pipeline);
            call("vkCmdBindDescriptorSets",cmd,1,pipelineLayout,0,1,setOut,0,NIL);
            var push=mem(8); i(push,0,count); i(push,4,mode); call("vkCmdPushConstants",cmd,pipelineLayout,COMPUTE_STAGE,0,8,push);
            call("vkCmdDispatch",cmd,gx,gy,1);
            var barrier=struct(24,46); i(barrier,16,64); i(barrier,20,8192);
            call("vkCmdPipelineBarrier",cmd,2048,16384,0,1,barrier,0,NIL,0,NIL);
            check("vkEndCommandBuffer",cmd);
            var submit=struct(72,4); i(submit,40,1); p(submit,48,cmdOut);
            check("vkQueueSubmit",queue,1,submit,NIL); check("vkQueueWaitIdle",queue);
            check("vkMapMemory",device,memory,0L,bytes,0,map);
            byte[] result;
            try { result=p(map,0).reinterpret(bytes).toArray(JAVA_BYTE); }
            finally { call("vkUnmapMemory",device,memory); }
            Files.write(output,result);
        } finally {
            int idle = (Integer)invoke("vkDeviceWaitIdle",true,device);
            if (idle != 0 && idle != -4) throw new IllegalStateException("vkDeviceWaitIdle: " + idle);

        }
    }
    @Override public void close() {
        RuntimeException failure=null;
        try { while(!cleanup.isEmpty()) try { cleanup.pop().run(); } catch(RuntimeException e) { if(failure==null)failure=e;else failure.addSuppressed(e); } }
        finally { arena.close(); }
        if(failure!=null)throw failure;
    }
    private static int number(String value,int min,int max) {
        int n=Integer.parseInt(value); if(n<min||n>max)throw new IllegalArgumentException("Invalid integer"); return n;
    }
    public static void main(String[] args) throws Exception {
        boolean list=args.length==1&&args[0].equals("list");
        boolean compute=args.length==7&&args[0].equals("compute");
        if(!list&&!compute)throw new IllegalArgumentException("Java worker supports list and standalone compute only");
        try(var worker=new VulkanWorker()) {
            worker.init();
            if(list)worker.list();
            else worker.compute(number(args[1],0,63),number(args[2],0,1)==1,number(args[3],1,MAX_PIXELS),number(args[4],0,1),Path.of(args[5]),Path.of(args[6]));
        }
    }
}
