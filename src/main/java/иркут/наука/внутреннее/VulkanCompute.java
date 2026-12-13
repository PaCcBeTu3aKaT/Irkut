package иркут.наука.внутреннее;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.nio.ByteOrder;
import java.util.HashMap;
import static java.lang.foreign.ValueLayout.*;
import static иркут.наука.внутреннее.VulkanLayout.*;

final class VulkanCompute implements AutoCloseable {
    private static final MemorySegment N = MemorySegment.NULL;
    private static final int GROUP = 64;
    private final Arena lifetime = Arena.ofShared();
    private final Linker linker = Linker.nativeLinker();
    private final HashMap<String, MethodHandle> functions = new HashMap<>();
    private SymbolLookup loader;
    private MemorySegment instance=N, physical=N, device=N, queue=N, setLayout=N, layout=N, pipeline=N;
    private int family, maxGroups, maxStorage;
    private int[] memoryFlags;
    private String deviceName;
    private boolean closed;
    private long dispatches;

    VulkanCompute() {
        try {
            String os=System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT);
            String arch=System.getProperty("os.arch").toLowerCase(java.util.Locale.ROOT);
            if (ADDRESS.byteSize()!=8 || ByteOrder.nativeOrder()!=ByteOrder.LITTLE_ENDIAN
                    || !(arch.equals("amd64") || arch.equals("x86_64"))
                    || !(os.contains("linux") || os.contains("windows")))
                throw new UnsupportedOperationException("Vulkan: unsupported ABI");
            String lib=System.getProperty("irkut.science.vulkan.library", os.contains("windows")?"vulkan-1.dll":"libvulkan.so.1");
            loader=SymbolLookup.libraryLookup(lib,lifetime);
            initialize();
        } catch (RuntimeException | LinkageError e) {
            try { close(); } catch (RuntimeException | LinkageError cleanup) { e.addSuppressed(cleanup); }
            throw e;
        }
    }

    private static ValueLayout argLayout(Object x) {
        if(x instanceof MemorySegment) return ADDRESS;
        if(x instanceof Integer) return JAVA_INT;
        if(x instanceof Long) return JAVA_LONG;
        throw new IllegalArgumentException("Invalid Vulkan argument");
    }

    private Object invoke(String name, boolean result, Object... args) {
        try {
            MethodHandle mh=functions.get(name);
            if(mh==null){
                MemoryLayout[] types=new MemoryLayout[args.length];
                for(int i=0;i<args.length;i++)types[i]=argLayout(args[i]);
                FunctionDescriptor fd=result?FunctionDescriptor.of(JAVA_INT,types):FunctionDescriptor.ofVoid(types);
                mh=linker.downcallHandle(loader.find(name).orElseThrow(),fd);
                functions.put(name,mh);
            }
            return mh.invokeWithArguments(args);
        } catch(RuntimeException | Error e){throw e;}
        catch(Throwable e){throw new IllegalStateException(name,e);}
    }

    private void ok(String name,Object... args){
        int result=(int)invoke(name,true,args);
        if(result!=VK_SUCCESS)throw new IllegalStateException(name+": VkResult "+result);
    }
    private void call(String name,Object... args){invoke(name,false,args);}
    private static MemorySegment s(Arena a,int bytes,int align){return a.allocate(bytes,align);}
    private static MemorySegment type(Arena a,int bytes,int align,int type){MemorySegment x=s(a,bytes,align);i(x,0,type);return x;}
    private static void i(MemorySegment s,long at,int v){s.set(JAVA_INT,at,v);}
    private static int i(MemorySegment s,long at){return s.get(JAVA_INT,at);}
    private static void l(MemorySegment s,long at,long v){s.set(JAVA_LONG,at,v);}
    private static long l(MemorySegment s,long at){return s.get(JAVA_LONG,at);}
    private static void ptr(MemorySegment s,long at,MemorySegment v){s.set(ADDRESS,at,v);}
    private static MemorySegment ptr(MemorySegment s,long at){return s.get(ADDRESS,at);}
    private static MemorySegment addr(Arena a,MemorySegment v){MemorySegment p=a.allocate(ADDRESS);ptr(p,0,v);return p;}
    private static boolean present(MemorySegment s){return s.address()!=0;}
    private MemorySegment create(Arena a,String name,MemorySegment parent,MemorySegment info){
        MemorySegment out=a.allocate(ADDRESS);
        ok(name,parent,info,N,out);
        return ptr(out,0);
    }

    private void initialize(){
        try(Arena a=Arena.ofConfined()){
            MemorySegment app=type(a,VkApplicationInfo_SIZE,VkApplicationInfo_ALIGN,VK_STRUCTURE_TYPE_APPLICATION_INFO);
            ptr(app,VkApplicationInfo_pApplicationName,a.allocateFrom("Irkut Science"));
            i(app,VkApplicationInfo_apiVersion,VK_API_VERSION_1_1);
            MemorySegment inst=type(a,VkInstanceCreateInfo_SIZE,VkInstanceCreateInfo_ALIGN,VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO);
            ptr(inst,VkInstanceCreateInfo_pApplicationInfo,app);
            if(Boolean.getBoolean("irkut.science.vulkan.validation")){
                i(inst,VkInstanceCreateInfo_enabledLayerCount,1);
                ptr(inst,VkInstanceCreateInfo_ppEnabledLayerNames,addr(a,a.allocateFrom("VK_LAYER_KHRONOS_validation")));
            }
            MemorySegment out=a.allocate(ADDRESS);
            ok("vkCreateInstance",inst,N,out);
            instance=ptr(out,0);
            MemorySegment count=a.allocate(JAVA_INT);
            ok("vkEnumeratePhysicalDevices",instance,count,N);
            int n=i(count,0);
            if(n<=0 || n>1024)throw new IllegalStateException("No Vulkan device");
            MemorySegment devices=a.allocate(ADDRESS,n);
            ok("vkEnumeratePhysicalDevices",instance,count,devices);
            int best=-1;
            for(int j=0;j<i(count,0);j++){
                MemorySegment ph=ptr(devices,j*ADDRESS.byteSize());
                MemorySegment features=s(a,VkPhysicalDeviceFeatures_SIZE,VkPhysicalDeviceFeatures_ALIGN);
                call("vkGetPhysicalDeviceFeatures",ph,features);
                if(i(features,VkPhysicalDeviceFeatures_shaderFloat64)==0)continue;
                MemorySegment props=s(a,VkPhysicalDeviceProperties_SIZE,VkPhysicalDeviceProperties_ALIGN);
                call("vkGetPhysicalDeviceProperties",ph,props);
                if(Integer.compareUnsigned(i(props,VkPhysicalDeviceProperties_apiVersion),VK_API_VERSION_1_1)<0)continue;
                int kind=i(props,VkPhysicalDeviceProperties_deviceType);
                if(kind==VK_PHYSICAL_DEVICE_TYPE_CPU && !Boolean.getBoolean("irkut.science.vulkan.allowSoftware"))continue;
                int lim=VkPhysicalDeviceProperties_limits;
                int groups=i(props,lim+VkPhysicalDeviceLimits_maxComputeWorkGroupCount);
                int storage=i(props,lim+VkPhysicalDeviceLimits_maxStorageBufferRange);
                if(groups<1 || Integer.toUnsignedLong(storage)<1024
                        || i(props,lim+VkPhysicalDeviceLimits_maxComputeWorkGroupInvocations)<GROUP
                        || i(props,lim+VkPhysicalDeviceLimits_maxComputeWorkGroupSize)<GROUP)continue;
                MemorySegment qcount=a.allocate(JAVA_INT);
                call("vkGetPhysicalDeviceQueueFamilyProperties",ph,qcount,N);
                int nq=i(qcount,0);
                if(nq<=0||nq>4096)continue;
                MemorySegment qs=s(a,Math.multiplyExact(nq,VkQueueFamilyProperties_SIZE),VkQueueFamilyProperties_ALIGN);
                call("vkGetPhysicalDeviceQueueFamilyProperties",ph,qcount,qs);
                int q=-1;
                for(int k=0;k<i(qcount,0);k++){
                    long offset=(long)k*VkQueueFamilyProperties_SIZE;
                    if((i(qs,offset+VkQueueFamilyProperties_queueFlags)&VK_QUEUE_COMPUTE_BIT)!=0
                            && i(qs,offset+VkQueueFamilyProperties_queueCount)>0){q=k;break;}
                }
                if(q<0)continue;
                MemorySegment mp=s(a,VkPhysicalDeviceMemoryProperties_SIZE,VkPhysicalDeviceMemoryProperties_ALIGN);
                call("vkGetPhysicalDeviceMemoryProperties",ph,mp);
                int nm=i(mp,VkPhysicalDeviceMemoryProperties_memoryTypeCount);
                if(nm<=0||nm>32)continue;
                int[] mf=new int[nm];
                boolean host=false;
                for(int k=0;k<nm;k++){
                    mf[k]=i(mp,VkPhysicalDeviceMemoryProperties_memoryTypes+(long)k*VkMemoryType_SIZE+VkMemoryType_propertyFlags);
                    host|=coherent(mf[k]);
                }
                if(!host)continue;
                int score=kind==2?3:kind==1?2:kind==VK_PHYSICAL_DEVICE_TYPE_CPU?0:1;
                if(score<=best)continue;
                best=score;physical=ph;family=q;memoryFlags=mf;
                maxGroups=Math.min(groups,65535);
                maxStorage=(int)Math.min(Integer.toUnsignedLong(storage),128L*1024*1024);
                deviceName=props.asSlice(VkPhysicalDeviceProperties_deviceName,256).getString(0);
            }
            if(best<0)throw new IllegalStateException("No eligible Vulkan FP64 compute device");
            MemorySegment priority=a.allocate(JAVA_FLOAT);priority.set(JAVA_FLOAT,0,1.0f);
            MemorySegment qinfo=type(a,VkDeviceQueueCreateInfo_SIZE,VkDeviceQueueCreateInfo_ALIGN,VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO);
            i(qinfo,VkDeviceQueueCreateInfo_queueFamilyIndex,family);
            i(qinfo,VkDeviceQueueCreateInfo_queueCount,1);
            ptr(qinfo,VkDeviceQueueCreateInfo_pQueuePriorities,priority);
            MemorySegment features=s(a,VkPhysicalDeviceFeatures_SIZE,VkPhysicalDeviceFeatures_ALIGN);
            i(features,VkPhysicalDeviceFeatures_shaderFloat64,1);
            MemorySegment dev=type(a,VkDeviceCreateInfo_SIZE,VkDeviceCreateInfo_ALIGN,VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO);
            i(dev,VkDeviceCreateInfo_queueCreateInfoCount,1);
            ptr(dev,VkDeviceCreateInfo_pQueueCreateInfos,qinfo);
            ptr(dev,VkDeviceCreateInfo_pEnabledFeatures,features);
            device=create(a,"vkCreateDevice",physical,dev);
            call("vkGetDeviceQueue",device,family,0,out);queue=ptr(out,0);
            MemorySegment binding=s(a,VkDescriptorSetLayoutBinding_SIZE,VkDescriptorSetLayoutBinding_ALIGN);
            i(binding,VkDescriptorSetLayoutBinding_descriptorType,VK_DESCRIPTOR_TYPE_STORAGE_BUFFER);
            i(binding,VkDescriptorSetLayoutBinding_descriptorCount,1);
            i(binding,VkDescriptorSetLayoutBinding_stageFlags,VK_SHADER_STAGE_COMPUTE_BIT);
            MemorySegment dsl=type(a,VkDescriptorSetLayoutCreateInfo_SIZE,VkDescriptorSetLayoutCreateInfo_ALIGN,VK_STRUCTURE_TYPE_DESCRIPTOR_SET_LAYOUT_CREATE_INFO);
            i(dsl,VkDescriptorSetLayoutCreateInfo_bindingCount,1);ptr(dsl,VkDescriptorSetLayoutCreateInfo_pBindings,binding);
            setLayout=create(a,"vkCreateDescriptorSetLayout",device,dsl);
            MemorySegment range=s(a,VkPushConstantRange_SIZE,VkPushConstantRange_ALIGN);
            i(range,VkPushConstantRange_stageFlags,VK_SHADER_STAGE_COMPUTE_BIT);i(range,VkPushConstantRange_size,40);
            MemorySegment pli=type(a,VkPipelineLayoutCreateInfo_SIZE,VkPipelineLayoutCreateInfo_ALIGN,VK_STRUCTURE_TYPE_PIPELINE_LAYOUT_CREATE_INFO);
            i(pli,VkPipelineLayoutCreateInfo_setLayoutCount,1);ptr(pli,VkPipelineLayoutCreateInfo_pSetLayouts,addr(a,setLayout));
            i(pli,VkPipelineLayoutCreateInfo_pushConstantRangeCount,1);ptr(pli,VkPipelineLayoutCreateInfo_pPushConstantRanges,range);
            layout=create(a,"vkCreatePipelineLayout",device,pli);
            byte[] binary;
            try(var in=VulkanCompute.class.getResourceAsStream("/irkut/science/vulkan/science.spv")){
                if(in==null)throw new IllegalStateException("SPIR-V resource missing");
                binary=in.readAllBytes();
            }catch(java.io.IOException e){throw new IllegalStateException(e);}
            if(binary.length<20||binary.length%4!=0)throw new IllegalStateException("Invalid SPIR-V size");
            MemorySegment code=s(a,binary.length,4);code.copyFrom(MemorySegment.ofArray(binary));
            MemorySegment sm=type(a,VkShaderModuleCreateInfo_SIZE,VkShaderModuleCreateInfo_ALIGN,VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO);
            l(sm,VkShaderModuleCreateInfo_codeSize,binary.length);ptr(sm,VkShaderModuleCreateInfo_pCode,code);
            MemorySegment module=create(a,"vkCreateShaderModule",device,sm);
            try{
                MemorySegment cp=type(a,VkComputePipelineCreateInfo_SIZE,VkComputePipelineCreateInfo_ALIGN,VK_STRUCTURE_TYPE_COMPUTE_PIPELINE_CREATE_INFO);
                MemorySegment stage=cp.asSlice(VkComputePipelineCreateInfo_stage,VkPipelineShaderStageCreateInfo_SIZE);
                i(stage,VkPipelineShaderStageCreateInfo_sType,VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO);
                i(stage,VkPipelineShaderStageCreateInfo_stage,VK_SHADER_STAGE_COMPUTE_BIT);
                ptr(stage,VkPipelineShaderStageCreateInfo_module,module);
                ptr(stage,VkPipelineShaderStageCreateInfo_pName,a.allocateFrom("main"));
                ptr(cp,VkComputePipelineCreateInfo_layout,layout);
                i(cp,VkComputePipelineCreateInfo_basePipelineIndex,-1);
                MemorySegment pipe=a.allocate(ADDRESS);
                int result=(int)invoke("vkCreateComputePipelines",true,device,N,1,cp,N,pipe);
                pipeline=ptr(pipe,0);
                if(result!=0)throw new IllegalStateException("vkCreateComputePipelines: "+result);
            }finally{call("vkDestroyShaderModule",device,module,N);}
        }
    }

    private static boolean coherent(int f){
        int need=VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT;
        return (f&need)==need;
    }
    String deviceName(){return deviceName;}
    synchronized long dispatches(){return dispatches;}
    synchronized boolean supports(int a,int b,int n){
        return !closed && n>0 && ((long)n+GROUP-1)/GROUP<=maxGroups
                && 8L*((long)a+b+n)<=maxStorage;
    }

    synchronized double[] run(int mode,int rows,int inner,int cols,double alpha,double[] x,double[] y,int n){
        if(!supports(x.length,y.length,n))throw new IllegalArgumentException("Vulkan dispatch exceeds limits");
        int bo=x.length,oo=Math.addExact(bo,y.length);
        long bytes=8L*(oo+(long)n);
        MemorySegment buffer=N,memory=N,descriptorPool=N,commandPool=N,mapped=N;
        try(Arena a=Arena.ofConfined()){
            MemorySegment bi=type(a,VkBufferCreateInfo_SIZE,VkBufferCreateInfo_ALIGN,VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO);
            l(bi,VkBufferCreateInfo_size,bytes);i(bi,VkBufferCreateInfo_usage,VK_BUFFER_USAGE_STORAGE_BUFFER_BIT);
            buffer=create(a,"vkCreateBuffer",device,bi);
            MemorySegment req=s(a,VkMemoryRequirements_SIZE,VkMemoryRequirements_ALIGN);
            call("vkGetBufferMemoryRequirements",device,buffer,req);
            int bits=i(req,VkMemoryRequirements_memoryTypeBits),mt=-1;
            for(int k=0;k<memoryFlags.length;k++)if((bits&(1<<k))!=0&&coherent(memoryFlags[k])){mt=k;break;}
            if(mt<0)throw new IllegalStateException("No host-coherent storage buffer memory");
            MemorySegment mi=type(a,VkMemoryAllocateInfo_SIZE,VkMemoryAllocateInfo_ALIGN,VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO);
            l(mi,VkMemoryAllocateInfo_allocationSize,l(req,VkMemoryRequirements_size));i(mi,VkMemoryAllocateInfo_memoryTypeIndex,mt);
            memory=create(a,"vkAllocateMemory",device,mi);
            ok("vkBindBufferMemory",device,buffer,memory,0L);
            MemorySegment mapOut=a.allocate(ADDRESS);
            ok("vkMapMemory",device,memory,0L,bytes,0,mapOut);mapped=ptr(mapOut,0);
            MemorySegment host=mapped.reinterpret(bytes);
            MemorySegment.copy(MemorySegment.ofArray(x),0,host,0,8L*x.length);
            MemorySegment.copy(MemorySegment.ofArray(y),0,host,8L*bo,8L*y.length);
            MemorySegment poolSize=s(a,VkDescriptorPoolSize_SIZE,VkDescriptorPoolSize_ALIGN);
            i(poolSize,VkDescriptorPoolSize_type,VK_DESCRIPTOR_TYPE_STORAGE_BUFFER);i(poolSize,VkDescriptorPoolSize_descriptorCount,1);
            MemorySegment dpi=type(a,VkDescriptorPoolCreateInfo_SIZE,VkDescriptorPoolCreateInfo_ALIGN,VK_STRUCTURE_TYPE_DESCRIPTOR_POOL_CREATE_INFO);
            i(dpi,VkDescriptorPoolCreateInfo_maxSets,1);i(dpi,VkDescriptorPoolCreateInfo_poolSizeCount,1);ptr(dpi,VkDescriptorPoolCreateInfo_pPoolSizes,poolSize);
            descriptorPool=create(a,"vkCreateDescriptorPool",device,dpi);
            MemorySegment dsa=type(a,VkDescriptorSetAllocateInfo_SIZE,VkDescriptorSetAllocateInfo_ALIGN,VK_STRUCTURE_TYPE_DESCRIPTOR_SET_ALLOCATE_INFO);
            ptr(dsa,VkDescriptorSetAllocateInfo_descriptorPool,descriptorPool);i(dsa,VkDescriptorSetAllocateInfo_descriptorSetCount,1);
            ptr(dsa,VkDescriptorSetAllocateInfo_pSetLayouts,addr(a,setLayout));
            MemorySegment setOut=a.allocate(ADDRESS);
            ok("vkAllocateDescriptorSets",device,dsa,setOut);
            MemorySegment set=ptr(setOut,0);
            MemorySegment dbi=s(a,VkDescriptorBufferInfo_SIZE,VkDescriptorBufferInfo_ALIGN);
            ptr(dbi,VkDescriptorBufferInfo_buffer,buffer);l(dbi,VkDescriptorBufferInfo_range,bytes);
            MemorySegment write=type(a,VkWriteDescriptorSet_SIZE,VkWriteDescriptorSet_ALIGN,VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET);
            ptr(write,VkWriteDescriptorSet_dstSet,set);i(write,VkWriteDescriptorSet_descriptorCount,1);
            i(write,VkWriteDescriptorSet_descriptorType,VK_DESCRIPTOR_TYPE_STORAGE_BUFFER);ptr(write,VkWriteDescriptorSet_pBufferInfo,dbi);
            call("vkUpdateDescriptorSets",device,1,write,0,N);
            MemorySegment cpi=type(a,VkCommandPoolCreateInfo_SIZE,VkCommandPoolCreateInfo_ALIGN,VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO);
            i(cpi,VkCommandPoolCreateInfo_queueFamilyIndex,family);
            commandPool=create(a,"vkCreateCommandPool",device,cpi);
            MemorySegment cbai=type(a,VkCommandBufferAllocateInfo_SIZE,VkCommandBufferAllocateInfo_ALIGN,VK_STRUCTURE_TYPE_COMMAND_BUFFER_ALLOCATE_INFO);
            ptr(cbai,VkCommandBufferAllocateInfo_commandPool,commandPool);i(cbai,VkCommandBufferAllocateInfo_commandBufferCount,1);
            MemorySegment cbout=a.allocate(ADDRESS);ok("vkAllocateCommandBuffers",device,cbai,cbout);
            MemorySegment cb=ptr(cbout,0);
            MemorySegment begin=type(a,VkCommandBufferBeginInfo_SIZE,VkCommandBufferBeginInfo_ALIGN,VK_STRUCTURE_TYPE_COMMAND_BUFFER_BEGIN_INFO);
            i(begin,VkCommandBufferBeginInfo_flags,VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT);
            ok("vkBeginCommandBuffer",cb,begin);
            call("vkCmdBindPipeline",cb,VK_PIPELINE_BIND_POINT_COMPUTE,pipeline);
            call("vkCmdBindDescriptorSets",cb,VK_PIPELINE_BIND_POINT_COMPUTE,layout,0,1,setOut,0,N);
            MemorySegment pc=s(a,40,8);
            int[] params={n,rows,inner,cols,bo,oo,mode,0};
            for(int k=0;k<params.length;k++)i(pc,4L*k,params[k]);
            pc.set(JAVA_DOUBLE,32,alpha);
            call("vkCmdPushConstants",cb,layout,VK_SHADER_STAGE_COMPUTE_BIT,0,40,pc);
            call("vkCmdDispatch",cb,(n+GROUP-1)/GROUP,1,1);
            MemorySegment barrier=type(a,VkMemoryBarrier_SIZE,VkMemoryBarrier_ALIGN,VK_STRUCTURE_TYPE_MEMORY_BARRIER);
            i(barrier,VkMemoryBarrier_srcAccessMask,VK_ACCESS_SHADER_WRITE_BIT);
            i(barrier,VkMemoryBarrier_dstAccessMask,VK_ACCESS_HOST_READ_BIT);
            call("vkCmdPipelineBarrier",cb,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_PIPELINE_STAGE_HOST_BIT,0,1,barrier,0,N,0,N);
            ok("vkEndCommandBuffer",cb);
            MemorySegment submit=type(a,VkSubmitInfo_SIZE,VkSubmitInfo_ALIGN,VK_STRUCTURE_TYPE_SUBMIT_INFO);
            i(submit,VkSubmitInfo_commandBufferCount,1);ptr(submit,VkSubmitInfo_pCommandBuffers,cbout);
            ok("vkQueueSubmit",queue,1,submit,N);
            ok("vkQueueWaitIdle",queue);
            double[] result=new double[n];
            MemorySegment.copy(host,8L*oo,MemorySegment.ofArray(result),0,8L*n);
            dispatches++;
            return result;
        }finally{
            if(present(commandPool))call("vkDestroyCommandPool",device,commandPool,N);
            if(present(descriptorPool))call("vkDestroyDescriptorPool",device,descriptorPool,N);
            if(present(mapped))call("vkUnmapMemory",device,memory);
            if(present(buffer))call("vkDestroyBuffer",device,buffer,N);
            if(present(memory))call("vkFreeMemory",device,memory,N);
        }
    }
    @Override public synchronized void close(){
        if(closed)return;
        closed=true;
        try{
            if(present(device)){
                if(present(pipeline))call("vkDestroyPipeline",device,pipeline,N);
                if(present(layout))call("vkDestroyPipelineLayout",device,layout,N);
                if(present(setLayout))call("vkDestroyDescriptorSetLayout",device,setLayout,N);
                call("vkDestroyDevice",device,N);
            }
            if(present(instance))call("vkDestroyInstance",instance,N);
        }finally{lifetime.close();}
    }
}
