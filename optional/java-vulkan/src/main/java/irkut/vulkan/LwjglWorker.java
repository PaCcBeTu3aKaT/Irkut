package irkut.vulkan;

import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.*;
import java.io.*;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.invoke.VarHandle;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import static org.lwjgl.vulkan.VK11.*;
import static org.lwjgl.vulkan.KHRSurface.*;
import static org.lwjgl.vulkan.KHRSwapchain.*;
import static org.lwjgl.glfw.GLFWVulkan.*;
import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.system.MemoryUtil.NULL;

public final class LwjglWorker implements AutoCloseable {
    private static final int MAX_PIXELS = 4194304;
    private static final long BUDGET = 268435456L;
    private VkInstance instance;
    VkPhysicalDevice physical;
    VkDevice device;
    VkQueue queue, presentQueue;
    int family, presentFamily;
    private Validation validation;
    VkCommandBuffer cmd;
    private int maxX, maxY;
    private long maxStorage;
    long pool, allocation;
    private long buffer, memory, capacity, mapped, descriptorRange;
    private long descriptorLayout, pipelineLayout, pipeline, descriptorPool, descriptorSet;
    long pipelines, buffers;
    private Graphics graphics;
    private Window window;
    static void check(int result, String operation) {
        if (result != VK_SUCCESS) throw new IllegalStateException(operation + ": " + result);
    }
    private void init() {
        try (var s = stackPush()) {
            var app = VkApplicationInfo.calloc(s).sType$Default().pApplicationName(s.UTF8("Irkut Vulkan")).apiVersion(VK_API_VERSION_1_1);
            var info = VkInstanceCreateInfo.calloc(s).sType$Default().pApplicationInfo(app);
            if(window!=null)info.ppEnabledExtensionNames(Objects.requireNonNull(glfwGetRequiredInstanceExtensions(),"GLFW Vulkan extensions"));
            if(Validation.requested()){validation=new Validation();validation.configure(info,s);}
            var p = s.mallocPointer(1);
            check(vkCreateInstance(info, null, p), "vkCreateInstance");
            instance = new VkInstance(p.get(0), info);
            if(validation!=null)validation.attach(instance,s);
            if(window!=null)window.surface(instance);
        }
    }
    private record Candidate(int index, VkPhysicalDevice handle, int family, int presentFamily, int type, int api, int vendor, int id, String name, int maxX, int maxY, long maxStorage) {}
    private List<Candidate> devices() {
        try (var s = stackPush()) {
            var n = s.mallocInt(1);
            check(vkEnumeratePhysicalDevices(instance,n,null),"vkEnumeratePhysicalDevices");
            if(n.get(0)<0 || n.get(0)>64) throw new IllegalStateException("Device count");
            if(n.get(0)==0) return List.of();
            var handles = s.mallocPointer(n.get(0));
            check(vkEnumeratePhysicalDevices(instance,n,handles),"vkEnumeratePhysicalDevices");
            var list = new ArrayList<Candidate>();
            for(int j=0;j<n.get(0);j++) {
                try(var t=stackPush()) {
                    var d=new VkPhysicalDevice(handles.get(j),instance);
                    var p=VkPhysicalDeviceProperties.calloc(t); vkGetPhysicalDeviceProperties(d,p);
                    if(Integer.compareUnsigned(p.apiVersion(),VK_API_VERSION_1_1)<0) continue;
                    var qn=t.mallocInt(1); vkGetPhysicalDeviceQueueFamilyProperties(d,qn,null);
                    if(qn.get(0)<=0||qn.get(0)>1024)continue;
                    var qs=VkQueueFamilyProperties.calloc(qn.get(0),t); vkGetPhysicalDeviceQueueFamilyProperties(d,qn,qs);
                    int[] flags=new int[qn.get(0)];boolean[] present=new boolean[flags.length];
                    for(int q=0;q<flags.length;q++){
                        if(qs.get(q).queueCount()==0)continue;
                        flags[q]=qs.get(q).queueFlags();
                        if(window==null)present[q]=true;
                        else{var supported=t.mallocInt(1);check(vkGetPhysicalDeviceSurfaceSupportKHR(d,q,window.surface,supported),"vkGetPhysicalDeviceSurfaceSupportKHR");present[q]=supported.get(0)!=0;}
                    }
                    int[] pair=QueueFamilies.select(flags,present);
                    if(pair!=null)list.add(new Candidate(j,d,pair[0],pair[1],p.deviceType(),p.apiVersion(),p.vendorID(),p.deviceID(),p.deviceNameString(),p.limits().maxComputeWorkGroupCount(0),p.limits().maxComputeWorkGroupCount(1),Integer.toUnsignedLong(p.limits().maxStorageBufferRange())));
                }
            }
            return list;
        }
    }
    private String deviceList() {
        var result=new StringBuilder();
        for(var d:devices())result.append(String.format(Locale.ROOT,"%d\t%s\t%s\t%s\t%s\t%s%n",d.index,Integer.toUnsignedString(d.type),Integer.toUnsignedString(d.api),Integer.toUnsignedString(d.vendor),Integer.toUnsignedString(d.id),HexFormat.of().formatHex(d.name.getBytes(StandardCharsets.UTF_8))));
        return result.toString();
    }
    private void list(){System.out.print(deviceList());}
    private void select(int index,boolean hardware) {
        var d=devices().stream().filter(x->x.index==index).findFirst().orElseThrow(()->new IllegalStateException("No compatible device at index"));
        if(hardware&&d.type!=VK_PHYSICAL_DEVICE_TYPE_INTEGRATED_GPU&&d.type!=VK_PHYSICAL_DEVICE_TYPE_DISCRETE_GPU)throw new IllegalStateException("GPU required");
        physical=d.handle; family=d.family;presentFamily=d.presentFamily;maxX=d.maxX;maxY=d.maxY;maxStorage=d.maxStorage;
        try(var s=stackPush()) {
            var qi=VkDeviceQueueCreateInfo.calloc(family==presentFamily?1:2,s);qi.get(0).sType$Default().queueFamilyIndex(family).pQueuePriorities(s.floats(1f));
            if(family!=presentFamily)qi.get(1).sType$Default().queueFamilyIndex(presentFamily).pQueuePriorities(s.floats(1f));
            var info=VkDeviceCreateInfo.calloc(s).sType$Default().pQueueCreateInfos(qi);
            if(window!=null)info.ppEnabledExtensionNames(s.pointers(s.UTF8(VK_KHR_SWAPCHAIN_EXTENSION_NAME)));
            var p=s.mallocPointer(1);check(vkCreateDevice(physical,info,null,p),"vkCreateDevice");device=new VkDevice(p.get(0),physical,info);
            vkGetDeviceQueue(device,family,0,p);queue=new VkQueue(p.get(0),device);
            if(family==presentFamily)presentQueue=queue;else{vkGetDeviceQueue(device,presentFamily,0,p);presentQueue=new VkQueue(p.get(0),device);}
            var ci=VkCommandPoolCreateInfo.calloc(s).sType$Default().queueFamilyIndex(family);
            var l=s.mallocLong(1);check(vkCreateCommandPool(device,ci,null,l),"vkCreateCommandPool");pool=l.get(0);
            var ai=VkCommandBufferAllocateInfo.calloc(s).sType$Default().commandPool(pool).level(VK_COMMAND_BUFFER_LEVEL_PRIMARY).commandBufferCount(1);
            check(vkAllocateCommandBuffers(device,ai,p),"vkAllocateCommandBuffers");cmd=new VkCommandBuffer(p.get(0),device);graphics=new Graphics(this);if(window!=null)window.attach(this);
        }
    }
    private void freeBuffer() {
        if(mapped!=0){vkUnmapMemory(device,memory);mapped=0;}
        if(buffer!=0){vkDestroyBuffer(device,buffer,null);buffer=0;}
        if(memory!=0){vkFreeMemory(device,memory,null);memory=0;}
        capacity=allocation=descriptorRange=0;
    }
    private void ensureBuffer(long bytes,long otherMemory) {
        if(bytes<=capacity) return;
        freeBuffer();
        try(var s=stackPush()) {
            var ci=VkBufferCreateInfo.calloc(s).sType$Default().size(bytes).usage(VK_BUFFER_USAGE_STORAGE_BUFFER_BIT).sharingMode(VK_SHARING_MODE_EXCLUSIVE);
            var p=s.mallocLong(1);check(vkCreateBuffer(device,ci,null,p),"vkCreateBuffer");buffer=p.get(0);
            var req=VkMemoryRequirements.calloc(s);vkGetBufferMemoryRequirements(device,buffer,req);
            if(req.size()<bytes || req.size()>BUDGET-otherMemory)throw new IllegalStateException("Memory budget exceeded");
            var props=VkPhysicalDeviceMemoryProperties.calloc(s);vkGetPhysicalDeviceMemoryProperties(physical,props);
            int type=-1, flags=VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT;
            for(int i=0;i<props.memoryTypeCount();i++)if((req.memoryTypeBits()&(1<<i))!=0&&(props.memoryTypes(i).propertyFlags()&flags)==flags){type=i;break;}
            if(type<0)throw new IllegalStateException("Memory type unavailable");
            var ai=VkMemoryAllocateInfo.calloc(s).sType$Default().allocationSize(req.size()).memoryTypeIndex(type);
            check(vkAllocateMemory(device,ai,null,p),"vkAllocateMemory");memory=p.get(0);allocation=req.size();
            check(vkBindBufferMemory(device,buffer,memory,0),"vkBindBufferMemory");
            var mappedOut=s.mallocPointer(1);check(vkMapMemory(device,memory,0,bytes,0,mappedOut),"vkMapMemory");mapped=mappedOut.get(0);capacity=bytes;buffers++;
        }catch(RuntimeException|Error e){freeBuffer();throw e;}
    }
    private void ensurePipeline() throws IOException {
        if(pipeline!=0)return;
        try(var s=stackPush()) {
            var p=s.mallocLong(1);
            var binding=VkDescriptorSetLayoutBinding.calloc(1,s);binding.get(0).binding(0).descriptorType(VK_DESCRIPTOR_TYPE_STORAGE_BUFFER).descriptorCount(1).stageFlags(VK_SHADER_STAGE_COMPUTE_BIT);
            var dl=VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(binding);
            check(vkCreateDescriptorSetLayout(device,dl,null,p),"vkCreateDescriptorSetLayout");descriptorLayout=p.get(0);
            var range=VkPushConstantRange.calloc(1,s);range.get(0).stageFlags(VK_SHADER_STAGE_COMPUTE_BIT).offset(0).size(8);
            var pl=VkPipelineLayoutCreateInfo.calloc(s).sType$Default().pSetLayouts(s.longs(descriptorLayout)).pPushConstantRanges(range);
            check(vkCreatePipelineLayout(device,pl,null,p),"vkCreatePipelineLayout");pipelineLayout=p.get(0);
            byte[] code;try(var stream=LwjglWorker.class.getResourceAsStream("/image.comp.spv")){code=Objects.requireNonNull(stream).readAllBytes();}
            var spv=s.malloc(4,code.length).put(code).flip();
            var si=VkShaderModuleCreateInfo.calloc(s).sType$Default().pCode(spv);
            check(vkCreateShaderModule(device,si,null,p),"vkCreateShaderModule");long shader=p.get(0);
            try {
                var pc=VkComputePipelineCreateInfo.calloc(1,s);pc.get(0).sType$Default().layout(pipelineLayout).basePipelineIndex(-1);
                pc.get(0).stage().sType$Default().stage(VK_SHADER_STAGE_COMPUTE_BIT).module(shader).pName(s.UTF8("main"));
                check(vkCreateComputePipelines(device,NULL,pc,null,p),"vkCreateComputePipelines");pipeline=p.get(0);pipelines++;
            }finally{vkDestroyShaderModule(device,shader,null);}
            var ps=VkDescriptorPoolSize.calloc(1,s);ps.get(0).type(VK_DESCRIPTOR_TYPE_STORAGE_BUFFER).descriptorCount(1);
            var dp=VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(1).pPoolSizes(ps);
            check(vkCreateDescriptorPool(device,dp,null,p),"vkCreateDescriptorPool");descriptorPool=p.get(0);
            var da=VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(descriptorPool).pSetLayouts(s.longs(descriptorLayout));
            check(vkAllocateDescriptorSets(device,da,p),"vkAllocateDescriptorSets");descriptorSet=p.get(0);
        }
    }
    private void compute(int count,int mode,Payload input,Payload output,long otherMemory) throws IOException {
        int bytes=Math.multiplyExact(count,4);
        if(input.size()!=bytes)throw new IllegalArgumentException("Input size");
        ensureBuffer(bytes,otherMemory);
        input.read(MemoryUtil.memByteBuffer(mapped,bytes));
        dispatchCompute(count,mode,buffer,true);
        output.write(MemoryUtil.memByteBuffer(mapped,bytes));
    }
    private void computeResident(int id,int count,int mode)throws IOException{
        int bytes=Math.multiplyExact(count,4);
        long handle=graphics.storageHandle(id,bytes);
        try{dispatchCompute(count,mode,handle,false);}finally{descriptorRange=0;}
    }
    private void dispatchCompute(int count,int mode,long handle,boolean reuse)throws IOException{
        int bytes=Math.multiplyExact(count,4),groups=(count+63)/64,gx=(int)Math.min(groups,Integer.toUnsignedLong(maxX));
        if(gx==0)throw new IllegalStateException("Device limits");int gy=(groups+gx-1)/gx;
        if(gy>Integer.toUnsignedLong(maxY)||bytes>maxStorage)throw new IllegalStateException("Device limits");
        ensurePipeline();
        try(var s=stackPush()) {
            if(!reuse||descriptorRange!=bytes){
                var bi=VkDescriptorBufferInfo.calloc(1,s);bi.get(0).buffer(handle).offset(0).range(bytes);
                var write=VkWriteDescriptorSet.calloc(1,s);write.get(0).sType$Default().dstSet(descriptorSet).dstBinding(0).descriptorType(VK_DESCRIPTOR_TYPE_STORAGE_BUFFER).descriptorCount(1).pBufferInfo(bi);
                vkUpdateDescriptorSets(device,write,null);descriptorRange=bytes;
            }
            check(vkResetCommandPool(device,pool,0),"vkResetCommandPool");
            var begin=VkCommandBufferBeginInfo.calloc(s).sType$Default().flags(VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT);
            check(vkBeginCommandBuffer(cmd,begin),"vkBeginCommandBuffer");
            vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,pipeline);
            vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,pipelineLayout,0,s.longs(descriptorSet),null);
            vkCmdPushConstants(cmd,pipelineLayout,VK_SHADER_STAGE_COMPUTE_BIT,0,s.ints(count,mode));
            vkCmdDispatch(cmd,gx,gy,1);
            var barrier=VkMemoryBarrier.calloc(1,s);barrier.get(0).sType$Default().srcAccessMask(VK_ACCESS_SHADER_WRITE_BIT).dstAccessMask(VK_ACCESS_HOST_READ_BIT|VK_ACCESS_HOST_WRITE_BIT|VK_ACCESS_SHADER_READ_BIT|VK_ACCESS_SHADER_WRITE_BIT);
            vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_PIPELINE_STAGE_HOST_BIT|VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,0,barrier,null,null);
            check(vkEndCommandBuffer(cmd),"vkEndCommandBuffer");
            var submit=VkSubmitInfo.calloc(s).sType$Default().pCommandBuffers(s.pointers(cmd.address()));
            check(vkQueueSubmit(queue,submit,NULL),"vkQueueSubmit");check(vkQueueWaitIdle(queue),"vkQueueWaitIdle");
        }
    }
    private void trim() {
        if(graphics!=null)graphics.close();
        if(descriptorPool!=0){vkDestroyDescriptorPool(device,descriptorPool,null);descriptorPool=0;descriptorSet=0;}
        if(pipeline!=0){vkDestroyPipeline(device,pipeline,null);pipeline=0;}
        if(pipelineLayout!=0){vkDestroyPipelineLayout(device,pipelineLayout,null);pipelineLayout=0;}
        if(descriptorLayout!=0){vkDestroyDescriptorSetLayout(device,descriptorLayout,null);descriptorLayout=0;}
        freeBuffer();
    }
    @Override public void close() {
        if(device!=null){vkDeviceWaitIdle(device);trim();if(window!=null)window.releaseDevice();if(pool!=0)vkDestroyCommandPool(device,pool,null);vkDestroyDevice(device,null);device=null;}
        if(window!=null)window.close();
        if(validation!=null)validation.detach(instance);
        if(instance!=null){vkDestroyInstance(instance,null);instance=null;}
        if(validation!=null){validation.close();validation=null;}
    }
    private static int number(String value,int min,int max){int n=Integer.parseInt(value);if(n<min||n>max)throw new IllegalArgumentException("Invalid integer");return n;}
    private static String line(InputStream in) throws IOException {
        var b=new ByteArrayOutputStream();for(int i=0;i<256;i++){int c=in.read();if(c<0){if(i==0)return null;throw new EOFException("Incomplete line");}if(c=='\n')return b.toString(StandardCharsets.US_ASCII);if(c=='\r'){if(in.read()=='\n')return b.toString(StandardCharsets.US_ASCII);throw new IOException("Invalid line ending");}if(c<32||c>126)throw new IOException("Invalid protocol");b.write(c);}throw new IOException("Protocol line too long");
    }
    private static int rgba(String s){long v=Long.parseLong(s);if(v<0||v>0xffffffffL)throw new IllegalArgumentException("Invalid color");return (int)v;}
    private void operation(String input,String[] p,Payload in,Payload out)throws IOException {
        graphics.waitWindowFrames();
        if(input.equals("trim"))trim();
        else if(p.length==3&&p[0].equals("compute"))compute(number(p[1],1,MAX_PIXELS),number(p[2],0,1),in,out,graphics.live);
        else if(p.length==5&&(p[0].equals("triangle")||p[0].equals("textured")||p[0].equals("perspective"))){graphics.perspective(p[0].equals("perspective"));graphics.triangle(number(p[1],1,MAX_PIXELS),number(p[2],1,MAX_PIXELS),rgba(p[3]),number(p[4],1,300000),!p[0].equals("triangle"),in,out);}
        else if(p.length==5&&p[0].equals("texture"))graphics.texture(number(p[1],1,MAX_PIXELS),number(p[2],1,MAX_PIXELS),number(p[3],0,1),number(p[4],0,2),in);
        else if(p.length==2&&p[0].equals("shader"))graphics.shader(number(p[1],20,MAX_PIXELS),in);
        else if(p.length==4&&p[0].equals("buffer-compute"))computeResident(number(p[1],1,Integer.MAX_VALUE),number(p[2],1,MAX_PIXELS),number(p[3],0,1));
        else if(p.length==4&&p[0].equals("buffer-create"))graphics.createBuffer(number(p[1],1,Integer.MAX_VALUE),number(p[2],1,1<<24),number(p[3],0,3));
        else if(p.length==4&&p[0].equals("buffer-write"))graphics.writeBuffer(number(p[1],1,Integer.MAX_VALUE),number(p[2],0,1<<24),number(p[3],1,1<<24),in);
        else if(p.length==4&&p[0].equals("buffer-read"))graphics.readBuffer(number(p[1],1,Integer.MAX_VALUE),number(p[2],0,1<<24),number(p[3],1,1<<24),out);
        else if(p.length==2&&p[0].equals("buffer-free"))graphics.freeBuffer(number(p[1],1,Integer.MAX_VALUE));
        else if(p.length==6&&p[0].equals("texture-create"))graphics.textureSlot(number(p[1],1,Integer.MAX_VALUE),number(p[2],1,MAX_PIXELS),number(p[3],1,MAX_PIXELS),number(p[4],0,1),number(p[5],0,2),in);
        else if(p.length==6&&p[0].equals("texture-update"))graphics.updateTexture(number(p[1],0,Integer.MAX_VALUE),number(p[2],0,MAX_PIXELS),number(p[3],0,MAX_PIXELS),number(p[4],1,MAX_PIXELS),number(p[5],1,MAX_PIXELS),in);
        else if(p.length==2&&p[0].equals("texture-select"))graphics.selectTexture(number(p[1],0,Integer.MAX_VALUE));
        else if(p.length==2&&p[0].equals("texture-delete"))graphics.freeTextureSlot(number(p[1],0,Integer.MAX_VALUE));
        else if(p.length==9&&p[0].equals("resident-draw")){int count=number(p[8],1,300000);if(count%3!=0)throw new IllegalArgumentException("Draw count");graphics.residentDraw(number(p[1],1,MAX_PIXELS),number(p[2],1,MAX_PIXELS),rgba(p[3]),number(p[4],0,2),number(p[5],1,Integer.MAX_VALUE),number(p[6],1,300000),number(p[7],0,Integer.MAX_VALUE),count,out);}
        else if(p.length==9&&p[0].equals("resident-transform")){int count=number(p[8],1,300000);if(count%3!=0)throw new IllegalArgumentException("Draw count");graphics.transformedDraw(number(p[1],1,MAX_PIXELS),number(p[2],1,MAX_PIXELS),rgba(p[3]),number(p[4],1,Integer.MAX_VALUE),number(p[5],1,Integer.MAX_VALUE),number(p[6],1,300000),number(p[7],0,Integer.MAX_VALUE),count,out);}
        else if(p.length==6&&p[0].equals("resident-batch"))graphics.batchDraw(number(p[1],1,MAX_PIXELS),number(p[2],1,MAX_PIXELS),rgba(p[3]),number(p[4],0,4),Graphics.decodeBatch(number(p[5],1,256),in),out);
        else if(input.equals("texture-free"))graphics.freeTexture();
        else if(input.equals("shader-default"))graphics.clearShader();
        else if(p.length==2&&p[0].equals("blend-2d"))graphics.blend2D(number(p[1],0,1)==1);
        else throw new IllegalArgumentException("Invalid command");
    }
    private long[] statistics(){return new long[]{pipelines,buffers,graphics.targets,Math.addExact(allocation,graphics.live)};}
    public static LwjglWorker openEmbedded(int index,boolean hardware) {
        configure();
        var worker=new LwjglWorker();
        try{worker.init();worker.select(index,hardware);return worker;}
        catch(RuntimeException|Error e){try{worker.close();}catch(RuntimeException|Error x){e.addSuppressed(x);}throw e;}
    }
    public static String listEmbedded() {
        configure();
        try(var worker=new LwjglWorker()){worker.init();return worker.deviceList();}
    }
    public long[] executeEmbedded(String command,byte[] input,byte[] output)throws IOException {
        if(device==null||window!=null)throw new IllegalStateException("Embedded offscreen worker required");
        operation(command,command.split(" ",-1),Payload.memory(input==null?new byte[0]:input),Payload.memory(output==null?new byte[0]:output));
        return statistics();
    }
    private static final int SHARED_THRESHOLD=1<<20,SHARED_CAPACITY=1<<24;
    private static MemorySegment sharedMap(Arena arena)throws IOException {
        try(var file=FileChannel.open(Path.of("transfer.map"),StandardOpenOption.READ,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){
            if(file.size()!=2L*SHARED_CAPACITY)throw new IOException("Invalid shared region size");
            return file.map(FileChannel.MapMode.READ_WRITE,0,2L*SHARED_CAPACITY,arena);
        }
    }
    private void serve(boolean binary,boolean shared) throws Exception {
        var protocol=new BufferedInputStream(System.in);
        var data=new DataInputStream(protocol);
        System.out.println(shared?"READY 3":binary?"READY 2":"READY 1");System.out.flush();
        try(var arena=Arena.ofConfined()){
            MemorySegment mapped=null;
            for(String input;(input=line(protocol))!=null;){
                var p=input.split(" ",-1);
                if(input.equals("quit"))return;
                Payload in=Payload.file(Path.of("input.rgba")),out=Payload.file(Path.of("output.rgba"));
                byte[] result=null;int outputSize=0;boolean mappedOutput=false;
                if(binary){
                    int length=data.readInt(),requestedOutput=shared?data.readInt():0;boolean mappedInput=length<0;
                    if(length < -SHARED_CAPACITY||length>SHARED_CAPACITY||mappedInput&&(!shared||length>-SHARED_THRESHOLD))throw new IOException("Invalid payload length");
                    if(mappedInput){if(mapped==null)mapped=sharedMap(arena);VarHandle.acquireFence();in=Payload.shared(mapped.asSlice(0,-length).asByteBuffer());}
                    else{byte[] bytes=new byte[length];data.readFully(bytes);in=Payload.memory(bytes);}
                    if(p.length==3&&p[0].equals("compute"))outputSize=Math.multiplyExact(number(p[1],1,MAX_PIXELS),4);
                    else if(p.length==4&&p[0].equals("buffer-read"))outputSize=number(p[3],1,SHARED_CAPACITY);
                    else if((p.length==6&&p[0].equals("resident-batch"))||(p.length==9&&(p[0].equals("resident-draw")||p[0].equals("resident-transform")))||p.length==5&&(p[0].equals("triangle")||p[0].equals("textured")||p[0].equals("perspective"))){long pixels=(long)number(p[1],1,MAX_PIXELS)*number(p[2],1,MAX_PIXELS);if(pixels>MAX_PIXELS)throw new IOException("Invalid output size");outputSize=(int)pixels*4;}
                    if(shared&&requestedOutput!=outputSize&&(outputSize<SHARED_THRESHOLD||requestedOutput!=-outputSize))throw new IOException("Invalid output descriptor");
                    mappedOutput=shared&&requestedOutput<0;
                    if(mappedOutput){if(mapped==null)mapped=sharedMap(arena);out=Payload.shared(mapped.asSlice(SHARED_CAPACITY,outputSize).asByteBuffer());}
                    else{result=new byte[outputSize];out=Payload.memory(result);}
                }
                if(window!=null&&input.equals("window-info")){window.update();window.status();continue;}
                if(window!=null&&p.length==3&&p[0].equals("window-resize")){window.resize(number(p[1],1,8192),number(p[2],1,8192));window.status();continue;}
                boolean present=window!=null&&p.length==3&&(p[0].equals("present")||p[0].equals("present-textured")||p[0].equals("present-perspective"));
                boolean batchPresent=window!=null&&p.length==4&&p[0].equals("present-batch");
                if(batchPresent)window.presentBatch(graphics,rgba(p[1]),number(p[2],0,4),Graphics.decodeBatch(number(p[3],1,256),in));
                else if(present){graphics.perspective(p[0].equals("present-perspective"));window.present(graphics,rgba(p[1]),number(p[2],1,300000),!p[0].equals("present"),in);}
                else operation(input,p,in,out);
                System.out.printf(Locale.ROOT,"OK %d %d %d %d%n",pipelines,buffers,graphics.targets,Math.addExact(allocation,graphics.live));if(present||batchPresent)window.status();
                if(mappedOutput)VarHandle.releaseFence();
                if(binary&&outputSize>0){var response=new DataOutputStream(System.out);response.writeInt(mappedOutput?-outputSize:outputSize);if(!mappedOutput)response.write(result);}System.out.flush();
            }
        }
    }
    private static synchronized void configure(){
        String os=System.getProperty("os.name").toLowerCase(Locale.ROOT);
        if(!Set.of("amd64","x86_64").contains(System.getProperty("os.arch"))||!(os.startsWith("windows")||os.startsWith("linux")))throw new IllegalStateException("Unsupported platform: Windows/Linux x64 required");
        if(org.lwjgl.system.Configuration.MEMORY_BACKEND.get()==null)org.lwjgl.system.Configuration.MEMORY_BACKEND.set("ffm");
    }
    private static void cleanupDirectory(){try{Path dir=Path.of("").toAbsolutePath().normalize();if(dir.getFileName().toString().startsWith("irkut-vk-")){try(var files=Files.walk(dir)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}}catch(IOException ignored){}}
    private static void watchParent(){
        String value=System.getProperty("irkut.vulkan.parent.pid");if(value==null)return;
        long pid=Long.parseLong(value),start=Long.getLong("irkut.vulkan.parent.start",-1L);
        Thread.ofPlatform().daemon().name("irkut-vulkan-parent-watch").start(()->{
            for(;;){var parent=ProcessHandle.of(pid);if(parent.isEmpty()||!parent.get().isAlive()||(start>=0&&parent.get().info().startInstant().map(t->t.toEpochMilli()!=start).orElse(false))){
                cleanupDirectory();
                Runtime.getRuntime().halt(125);
            }try{Thread.sleep(100);}catch(InterruptedException ignored){}}
        });
    }
    public static void main(String[] args)throws Exception {
        watchParent();configure();
        boolean shared=args.length>0&&(args[0].equals("serve-shared")||args[0].equals("window-shared"));
        boolean binary=shared||args.length>0&&(args[0].equals("serve-binary")||args[0].equals("window-binary"));
        boolean list=args.length==1&&args[0].equals("list"),compute=args.length==7&&args[0].equals("compute"),serve=args.length==3&&(args[0].equals("serve")||args[0].equals("serve-binary")||args[0].equals("serve-shared")),triangle=args.length==9&&args[0].equals("triangle"),window=args.length==5&&(args[0].equals("window")||args[0].equals("window-binary")||args[0].equals("window-shared"));
        if(!list&&!compute&&!serve&&!triangle&&!window)throw new IllegalArgumentException("Usage: list | compute | triangle | serve | window");
        try(var worker=new LwjglWorker()){
            if(window)worker.window=new Window(number(args[3],1,8192),number(args[4],1,8192));
            worker.init();if(list)worker.list();else{int index=number(args[1],0,63);boolean hardware=number(args[2],0,1)==1;worker.select(index,hardware);
                if(compute)worker.compute(number(args[3],1,MAX_PIXELS),number(args[4],0,1),Payload.file(Path.of(args[5])),Payload.file(Path.of(args[6])),0);else if(triangle)worker.graphics.triangle(number(args[3],1,MAX_PIXELS),number(args[4],1,MAX_PIXELS),rgba(args[5]),number(args[6],1,300000),false,Payload.file(Path.of(args[7])),Payload.file(Path.of(args[8])));else worker.serve(binary,shared);}
        }finally{if(binary&&System.getProperty("irkut.vulkan.parent.pid")!=null)cleanupDirectory();}
    }
}
