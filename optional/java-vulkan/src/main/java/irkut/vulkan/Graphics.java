package irkut.vulkan;

import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.*;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.vulkan.VK11.*;
import static org.lwjgl.vulkan.KHRSwapchain.VK_IMAGE_LAYOUT_PRESENT_SRC_KHR;

final class Graphics implements AutoCloseable {
    private static final long BUDGET=268435456L;
    private static final int LIMIT=4194304, COLOR=VK_FORMAT_R8G8B8A8_UNORM;
    private final LwjglWorker w;
    private final VkDevice d;
    private final VkCommandBuffer cmd;
    private final Map<Long,Long> allocations=new HashMap<>();
    long live, targets;
    private Buffer vertices, readback;
    private Image color, depth, texture;
    private long sampler, pass, framebuffer, layout, pipeline, texLayout, texPool, texSet;
    private int width,height,windowFormat;
    private boolean textured, textureBound, blend2D, perspective;
    private int depthFormat, frameCursor, transformKind;
    private long transformLayout,transformPool,transformSet;
    private final WindowFrame[] windowFrames=new WindowFrame[2];
    private byte[] custom;
    private final Map<Integer,Buffer> userBuffers=new HashMap<>();
    private final Map<Integer,Integer> userUsages=new HashMap<>();
    private record Resident(Image image,long sampler){}
    private final Map<Integer,Resident> resident=new HashMap<>();
    private int activeTexture=-1;
    private static int usage(int kind){return switch(kind){
        case 0->VK_BUFFER_USAGE_VERTEX_BUFFER_BIT;case 1->VK_BUFFER_USAGE_INDEX_BUFFER_BIT;
        case 2->VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT;case 3->VK_BUFFER_USAGE_STORAGE_BUFFER_BIT;
        default->throw new IllegalArgumentException("Buffer usage");};}
    void createBuffer(int id,int size,int kind){
        if(userBuffers.size()>=256||userBuffers.containsKey(id))throw new IllegalArgumentException("Buffer slot");
        var b=new Buffer(size,usage(kind));try{MemoryUtil.memSet(b.mapped,0,size);userBuffers.put(id,b);userUsages.put(id,kind);}catch(RuntimeException|Error e){userBuffers.remove(id);userUsages.remove(id);b.close();throw e;}
    }
    private Buffer userBuffer(int id){return Objects.requireNonNull(userBuffers.get(id),"Unknown buffer");}
    private ByteBuffer bufferRange(int id,int offset,int size){
        var b=userBuffer(id);if(offset<0||size<1||(long)offset+size>b.size)throw new IllegalArgumentException("Buffer range");
        return b.data(b.size).position(offset).limit(offset+size).slice();
    }
    void writeBuffer(int id,int offset,int size,Payload input)throws IOException{input.read(bufferRange(id,offset,size));}
    void readBuffer(int id,int offset,int size,Payload output)throws IOException{output.write(bufferRange(id,offset,size));}
    long storageHandle(int id,int size){var b=userBuffer(id);if(userUsages.get(id)!=3||size<1||size>b.size)throw new IllegalArgumentException("Storage buffer range");return b.handle;}
    void freeBuffer(int id){var b=userBuffer(id);userBuffers.remove(id);userUsages.remove(id);b.close();}
    void selectTexture(int id){
        var r=Objects.requireNonNull(resident.get(id),"Unknown texture");
        activeTexture=id;texture=r.image();sampler=r.sampler();textureBound=false;
    }
    void freeTextureSlot(int id){
        var r=resident.remove(id);if(r!=null){if(activeTexture==id){activeTexture=-1;texture=null;sampler=0;textureBound=false;}vkDestroySampler(d,r.sampler(),null);r.image().close();}
    }
    void textureSlot(int id,int x,int y,int filter,int address,Payload input)throws IOException{
        if(!resident.containsKey(id)&&resident.size()>=256)throw new IllegalArgumentException("Texture slots");
        dimensions(x,y,false);if(input.size()!=(long)x*y*4)throw new IllegalArgumentException("Input size");
        int old=activeTexture;freeTextureSlot(id);activeTexture=-1;texture=null;sampler=0;textureBound=false;
        try{uploadTexture(x,y,filter,address,input);resident.put(id,new Resident(texture,sampler));activeTexture=id;}
        catch(IOException|RuntimeException|Error e){if(sampler!=0)vkDestroySampler(d,sampler,null);if(texture!=null)texture.close();sampler=0;texture=null;if(resident.containsKey(old))selectTexture(old);throw e;}
    }
    Graphics(LwjglWorker w){this.w=w;d=w.device;cmd=w.cmd;}
    private static void check(int r,String op){LwjglWorker.check(r,op);}
    private long allocate(VkMemoryRequirements req,int flags){
        if(req.size()<=0||req.size()>BUDGET-w.allocation-live)throw new IllegalStateException("Memory budget exceeded");
        try(var s=stackPush()){
            var props=VkPhysicalDeviceMemoryProperties.calloc(s);vkGetPhysicalDeviceMemoryProperties(w.physical,props);
            int type=-1;for(int i=0;i<props.memoryTypeCount();i++)if((req.memoryTypeBits()&(1<<i))!=0&&(props.memoryTypes(i).propertyFlags()&flags)==flags){type=i;break;}
            if(type<0)throw new IllegalStateException("Memory type unavailable");
            var p=s.mallocLong(1);check(vkAllocateMemory(d,VkMemoryAllocateInfo.calloc(s).sType$Default().allocationSize(req.size()).memoryTypeIndex(type),null,p),"vkAllocateMemory graphics");
            long m=p.get(0);allocations.put(m,req.size());live+=req.size();return m;
        }
    }
    private void free(long m){if(m!=0){long size=Objects.requireNonNull(allocations.remove(m));vkFreeMemory(d,m,null);live-=size;}}
    private final class Buffer implements AutoCloseable {
        long handle,mem,mapped;final int size;
        Buffer(int size,int usage){this.size=size;
            try(var s=stackPush()){
                var p=s.mallocLong(1);check(vkCreateBuffer(d,VkBufferCreateInfo.calloc(s).sType$Default().size(size).usage(usage).sharingMode(VK_SHARING_MODE_EXCLUSIVE),null,p),"vkCreateBuffer graphics");handle=p.get(0);
                var req=VkMemoryRequirements.calloc(s);vkGetBufferMemoryRequirements(d,handle,req);mem=allocate(req,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
                check(vkBindBufferMemory(d,handle,mem,0),"vkBindBufferMemory graphics");var out=s.mallocPointer(1);check(vkMapMemory(d,mem,0,size,0,out),"vkMapMemory graphics");mapped=out.get(0);w.buffers++;
            }catch(RuntimeException|Error e){close();throw e;}
        }
        ByteBuffer data(int n){if(n<0||n>size)throw new IllegalArgumentException("Buffer size");return MemoryUtil.memByteBuffer(mapped,n);}
        public void close(){if(mapped!=0){vkUnmapMemory(d,mem);mapped=0;}if(handle!=0){vkDestroyBuffer(d,handle,null);handle=0;}free(mem);mem=0;}
    }
    private final class Image implements AutoCloseable {
        long handle,mem,view;final int width,height;
        Image(int x,int y,int format,int usage,int aspect){
            width=x;height=y;
            try(var s=stackPush()){
                var ci=VkImageCreateInfo.calloc(s).sType$Default().imageType(VK_IMAGE_TYPE_2D).format(format).mipLevels(1).arrayLayers(1).samples(VK_SAMPLE_COUNT_1_BIT).tiling(VK_IMAGE_TILING_OPTIMAL).usage(usage).sharingMode(VK_SHARING_MODE_EXCLUSIVE).initialLayout(VK_IMAGE_LAYOUT_UNDEFINED);ci.extent().set(x,y,1);
                var p=s.mallocLong(1);check(vkCreateImage(d,ci,null,p),"vkCreateImage");handle=p.get(0);
                var req=VkMemoryRequirements.calloc(s);vkGetImageMemoryRequirements(d,handle,req);mem=allocate(req,VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);check(vkBindImageMemory(d,handle,mem,0),"vkBindImageMemory");
                var vi=VkImageViewCreateInfo.calloc(s).sType$Default().image(handle).viewType(VK_IMAGE_VIEW_TYPE_2D).format(format);vi.subresourceRange().set(aspect,0,1,0,1);
                check(vkCreateImageView(d,vi,null,p),"vkCreateImageView");view=p.get(0);
            }catch(RuntimeException|Error e){close();throw e;}
        }
        public void close(){if(view!=0){vkDestroyImageView(d,view,null);view=0;}if(handle!=0){vkDestroyImage(d,handle,null);handle=0;}free(mem);mem=0;}
    }
    private void begin(){begin(cmd,w.pool);}
    private void begin(VkCommandBuffer cmd,long pool){try(var s=stackPush()){check(vkResetCommandPool(d,pool,0),"vkResetCommandPool");check(vkBeginCommandBuffer(cmd,VkCommandBufferBeginInfo.calloc(s).sType$Default().flags(VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT)),"vkBeginCommandBuffer");}}
    private void submit(){try(var s=stackPush()){check(vkEndCommandBuffer(cmd),"vkEndCommandBuffer");check(vkQueueSubmit(w.queue,VkSubmitInfo.calloc(s).sType$Default().pCommandBuffers(s.pointers(cmd.address())),0),"vkQueueSubmit");check(vkQueueWaitIdle(w.queue),"vkQueueWaitIdle");}}
    private int features(int format){try(var s=stackPush()){var f=VkFormatProperties.calloc(s);vkGetPhysicalDeviceFormatProperties(w.physical,format,f);return f.optimalTilingFeatures();}}
    private void dimensions(int x,int y,boolean target){if(x<1||y<1||(long)x*y>LIMIT)throw new IllegalArgumentException("Image limits");try(var s=stackPush()){var p=VkPhysicalDeviceProperties.calloc(s);vkGetPhysicalDeviceProperties(w.physical,p);var l=p.limits();if(x>l.maxImageDimension2D()||y>l.maxImageDimension2D()||target&&(x>l.maxFramebufferWidth()||y>l.maxFramebufferHeight()))throw new IllegalArgumentException("Device image limits");}}
    private static VkBufferImageCopy.Buffer copy(org.lwjgl.system.MemoryStack s,int x,int y){var c=VkBufferImageCopy.calloc(1,s);c.get(0).imageSubresource().set(VK_IMAGE_ASPECT_COLOR_BIT,0,0,1);c.get(0).imageExtent().set(x,y,1);return c;}
    void texture(int x,int y,int filter,int address,Payload input)throws IOException{textureSlot(0,x,y,filter,address,input);}
    private void uploadTexture(int x,int y,int filter,int address,Payload input)throws IOException{
        dimensions(x,y,false);int needed=VK_FORMAT_FEATURE_SAMPLED_IMAGE_BIT|VK_FORMAT_FEATURE_TRANSFER_DST_BIT|(filter==1?VK_FORMAT_FEATURE_SAMPLED_IMAGE_FILTER_LINEAR_BIT:0);if((features(COLOR)&needed)!=needed)throw new IllegalStateException("Texture format unsupported");
        int bytes=x*y*4;if(input.size()!=bytes)throw new IllegalArgumentException("Input size");
        try(var staging=new Buffer(bytes,VK_BUFFER_USAGE_TRANSFER_SRC_BIT);var s=stackPush()){
            input.read(staging.data(bytes));texture=new Image(x,y,COLOR,VK_IMAGE_USAGE_TRANSFER_DST_BIT|VK_IMAGE_USAGE_SAMPLED_BIT,VK_IMAGE_ASPECT_COLOR_BIT);
            int a=switch(address){case 0->VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE;case 1->VK_SAMPLER_ADDRESS_MODE_REPEAT;case 2->VK_SAMPLER_ADDRESS_MODE_MIRRORED_REPEAT;default->throw new IllegalArgumentException("Address");};int f=filter==1?VK_FILTER_LINEAR:VK_FILTER_NEAREST;
            var si=VkSamplerCreateInfo.calloc(s).sType$Default().magFilter(f).minFilter(f).mipmapMode(VK_SAMPLER_MIPMAP_MODE_NEAREST).addressModeU(a).addressModeV(a).addressModeW(a).maxLod(0);
            var p=s.mallocLong(1);check(vkCreateSampler(d,si,null,p),"vkCreateSampler");sampler=p.get(0);
            var b=VkImageMemoryBarrier.calloc(1,s);b.get(0).sType$Default().dstAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).oldLayout(VK_IMAGE_LAYOUT_UNDEFINED).newLayout(VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL).srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).image(texture.handle).subresourceRange().set(VK_IMAGE_ASPECT_COLOR_BIT,0,1,0,1);
            begin();vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,0,null,null,b);vkCmdCopyBufferToImage(cmd,staging.handle,texture.handle,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,copy(s,x,y));
            b.get(0).srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_SHADER_READ_BIT).oldLayout(VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL).newLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL);
            vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,0,null,null,b);submit();
        }
    }
    void updateTexture(int id,int x,int y,int width,int height,Payload input)throws IOException{
        var r=Objects.requireNonNull(resident.get(id),"Unknown texture");var img=r.image();
        if(x<0||y<0||width<1||height<1||(long)x+width>img.width||(long)y+height>img.height||input.size()!=width*height*4L)throw new IllegalArgumentException("Texture update range");
        try(var staging=new Buffer(width*height*4,VK_BUFFER_USAGE_TRANSFER_SRC_BIT);var s=stackPush()){
            input.read(staging.data(width*height*4));
            var b=VkImageMemoryBarrier.calloc(1,s);b.get(0).sType$Default().srcAccessMask(VK_ACCESS_SHADER_READ_BIT).dstAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).oldLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL).newLayout(VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL).srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).image(img.handle).subresourceRange().set(VK_IMAGE_ASPECT_COLOR_BIT,0,1,0,1);
            begin();vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,VK_PIPELINE_STAGE_TRANSFER_BIT,0,null,null,b);
            var region=copy(s,width,height);region.get(0).imageOffset().set(x,y,0);vkCmdCopyBufferToImage(cmd,staging.handle,img.handle,VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,region);
            b.get(0).srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_SHADER_READ_BIT).oldLayout(VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL).newLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL);
            vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,0,null,null,b);submit();
        }
    }
    void freeTexture(){if(activeTexture>=0)freeTextureSlot(activeTexture);}
    void shader(int bytes,Payload input)throws IOException{if(bytes<20||bytes%4!=0||bytes>LIMIT)throw new IllegalArgumentException("Shader length");byte[] data=input.readBytes(bytes);if(ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).getInt()!=0x07230203)throw new IllegalArgumentException("SPIR-V magic");clearShader();custom=data;}
    void clearShader(){if(textured)freeTarget();custom=null;}
    private void textureLayout(){try(var s=stackPush()){
        var b=VkDescriptorSetLayoutBinding.calloc(1,s);b.get(0).binding(0).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1).stageFlags(VK_SHADER_STAGE_FRAGMENT_BIT);
        var p=s.mallocLong(1);check(vkCreateDescriptorSetLayout(d,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(b),null,p),"vkCreateDescriptorSetLayout");texLayout=p.get(0);
        var ps=VkDescriptorPoolSize.calloc(1,s);ps.get(0).type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1);
        check(vkCreateDescriptorPool(d,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(1).pPoolSizes(ps),null,p),"vkCreateDescriptorPool");texPool=p.get(0);
        check(vkAllocateDescriptorSets(d,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(texPool).pSetLayouts(s.longs(texLayout)),p),"vkAllocateDescriptorSets");texSet=p.get(0);
    }}
    private int transformDescriptorType(){return transformKind==2?VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER:VK_DESCRIPTOR_TYPE_STORAGE_BUFFER;}
    private void createTransformLayout(){try(var s=stackPush()){
        int type=transformDescriptorType();
        var b=VkDescriptorSetLayoutBinding.calloc(1,s);b.get(0).binding(0).descriptorType(type).descriptorCount(1).stageFlags(VK_SHADER_STAGE_VERTEX_BIT);
        var p=s.mallocLong(1);check(vkCreateDescriptorSetLayout(d,VkDescriptorSetLayoutCreateInfo.calloc(s).sType$Default().pBindings(b),null,p),"vkCreateDescriptorSetLayout transform");transformLayout=p.get(0);
        var ps=VkDescriptorPoolSize.calloc(1,s);ps.get(0).type(type).descriptorCount(1);
        check(vkCreateDescriptorPool(d,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(1).pPoolSizes(ps),null,p),"vkCreateDescriptorPool transform");transformPool=p.get(0);
        check(vkAllocateDescriptorSets(d,VkDescriptorSetAllocateInfo.calloc(s).sType$Default().descriptorPool(transformPool).pSetLayouts(s.longs(transformLayout)),p),"vkAllocateDescriptorSets transform");transformSet=p.get(0);
    }}
    private void bindTransform(Buffer matrix){try(var s=stackPush()){
        var info=VkDescriptorBufferInfo.calloc(1,s);info.get(0).buffer(matrix.handle).offset(0).range(64);
        var wr=VkWriteDescriptorSet.calloc(1,s);wr.get(0).sType$Default().dstSet(transformSet).dstBinding(0).descriptorType(transformDescriptorType()).descriptorCount(1).pBufferInfo(info);
        vkUpdateDescriptorSets(d,wr,null);
    }}
    private void transform(int kind){if(transformKind!=kind||perspective){waitWindowFrames();freeTarget();transformKind=kind;perspective=false;}}
    private void bindTexture(){if(textureBound)return;try(var s=stackPush()){var i=VkDescriptorImageInfo.calloc(1,s);i.get(0).sampler(sampler).imageView(texture.view).imageLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL);var wr=VkWriteDescriptorSet.calloc(1,s);wr.get(0).sType$Default().dstSet(texSet).dstBinding(0).descriptorCount(1).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).pImageInfo(i);vkUpdateDescriptorSets(d,wr,null);textureBound=true;}}
    private long module(String name,byte[] code)throws IOException{if(code==null)try(var in=Graphics.class.getResourceAsStream("/"+name+".spv")){code=Objects.requireNonNull(in).readAllBytes();}var data=MemoryUtil.memAlloc(code.length);try(var s=stackPush()){data.put(code).flip();var p=s.mallocLong(1);check(vkCreateShaderModule(d,VkShaderModuleCreateInfo.calloc(s).sType$Default().pCode(data),null,p),"vkCreateShaderModule");return p.get(0);}finally{MemoryUtil.memFree(data);}}
    void blend2D(boolean enabled){
        if(blend2D==enabled)return;
        waitWindowFrames();freeTarget();blend2D=enabled;
    }
    void perspective(boolean enabled){
        if(perspective==enabled&&transformKind==0)return;
        waitWindowFrames();freeTarget();perspective=enabled;transformKind=0;
    }
    private void target(int x,int y,boolean tex,int format)throws IOException{
        if(width==x&&height==y&&textured==tex&&windowFormat==format)return;
        waitWindowFrames();freeTarget();textured=tex;windowFormat=format;if(tex)textureLayout();if(transformKind!=0)createTransformLayout();
        int colorFormat=format==0?COLOR:format;int needed=VK_FORMAT_FEATURE_COLOR_ATTACHMENT_BIT|(blend2D?VK_FORMAT_FEATURE_COLOR_ATTACHMENT_BLEND_BIT:0)|(format==0?VK_FORMAT_FEATURE_TRANSFER_SRC_BIT:0);if((features(colorFormat)&needed)!=needed)throw new IllegalStateException("Color format unsupported");int df=VK_FORMAT_D32_SFLOAT;if((features(df)&VK_FORMAT_FEATURE_DEPTH_STENCIL_ATTACHMENT_BIT)==0)df=VK_FORMAT_D16_UNORM;if((features(df)&VK_FORMAT_FEATURE_DEPTH_STENCIL_ATTACHMENT_BIT)==0)throw new IllegalStateException("Depth format unsupported");
        depthFormat=df;
        if(format==0){color=new Image(x,y,COLOR,VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT,VK_IMAGE_ASPECT_COLOR_BIT);depth=new Image(x,y,df,VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);}
        try(var s=stackPush()){
            var att=VkAttachmentDescription.calloc(2,s);att.get(0).format(colorFormat).samples(VK_SAMPLE_COUNT_1_BIT).loadOp(VK_ATTACHMENT_LOAD_OP_CLEAR).storeOp(VK_ATTACHMENT_STORE_OP_STORE).stencilLoadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE).stencilStoreOp(VK_ATTACHMENT_STORE_OP_DONT_CARE).initialLayout(VK_IMAGE_LAYOUT_UNDEFINED).finalLayout(format==0?VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL:VK_IMAGE_LAYOUT_PRESENT_SRC_KHR);
            att.get(1).format(df).samples(VK_SAMPLE_COUNT_1_BIT).loadOp(VK_ATTACHMENT_LOAD_OP_CLEAR).storeOp(VK_ATTACHMENT_STORE_OP_DONT_CARE).stencilLoadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE).stencilStoreOp(VK_ATTACHMENT_STORE_OP_DONT_CARE).initialLayout(VK_IMAGE_LAYOUT_UNDEFINED).finalLayout(VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL);
            var ref=VkAttachmentReference.calloc(1,s);ref.get(0).attachment(0).layout(VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL);var dr=VkAttachmentReference.calloc(s).attachment(1).layout(VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL);
            var sub=VkSubpassDescription.calloc(1,s);sub.get(0).pipelineBindPoint(VK_PIPELINE_BIND_POINT_GRAPHICS).colorAttachmentCount(1).pColorAttachments(ref).pDepthStencilAttachment(dr);
            var dep=VkSubpassDependency.calloc(2,s);dep.get(0).srcSubpass(VK_SUBPASS_EXTERNAL).dstSubpass(0).srcStageMask(format==0?VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT:VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT).dstStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT|VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT|VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT).dstAccessMask(VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT|VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT|(blend2D?VK_ACCESS_COLOR_ATTACHMENT_READ_BIT:0));dep.get(1).srcSubpass(0).dstSubpass(VK_SUBPASS_EXTERNAL).srcStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT).dstStageMask(format==0?VK_PIPELINE_STAGE_TRANSFER_BIT:VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT).srcAccessMask(VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT).dstAccessMask(format==0?VK_ACCESS_TRANSFER_READ_BIT:0);
            var p=s.mallocLong(1);check(vkCreateRenderPass(d,VkRenderPassCreateInfo.calloc(s).sType$Default().pAttachments(att).pSubpasses(sub).pDependencies(dep),null,p),"vkCreateRenderPass");pass=p.get(0);
            if(format==0){check(vkCreateFramebuffer(d,VkFramebufferCreateInfo.calloc(s).sType$Default().renderPass(pass).pAttachments(s.longs(color.view,depth.view)).width(x).height(y).layers(1),null,p),"vkCreateFramebuffer");framebuffer=p.get(0);}
            var lc=VkPipelineLayoutCreateInfo.calloc(s).sType$Default();if(transformKind!=0)lc.pSetLayouts(s.longs(texLayout,transformLayout));else if(tex)lc.pSetLayouts(s.longs(texLayout));check(vkCreatePipelineLayout(d,lc,null,p),"vkCreatePipelineLayout");layout=p.get(0);
            long vert=0,frag=0;try{
                vert=module(transformKind==2?"transform-uniform.vert":transformKind==3?"transform-storage.vert":tex?(perspective?"perspective.vert":"textured.vert"):"triangle.vert",null);frag=module(tex?"textured.frag":"triangle.frag",tex?custom:null);
                var stages=VkPipelineShaderStageCreateInfo.calloc(2,s);stages.get(0).sType$Default().stage(VK_SHADER_STAGE_VERTEX_BIT).module(vert).pName(s.UTF8("main"));stages.get(1).sType$Default().stage(VK_SHADER_STAGE_FRAGMENT_BIT).module(frag).pName(s.UTF8("main"));
                var vb=VkVertexInputBindingDescription.calloc(1,s);vb.get(0).binding(0).stride(tex?(perspective?40:36):28).inputRate(VK_VERTEX_INPUT_RATE_VERTEX);var va=VkVertexInputAttributeDescription.calloc(tex?(perspective?4:3):2,s);va.get(0).location(0).binding(0).format(VK_FORMAT_R32G32B32_SFLOAT).offset(0);va.get(1).location(1).binding(0).format(VK_FORMAT_R32G32B32A32_SFLOAT).offset(12);if(tex)va.get(2).location(2).binding(0).format(VK_FORMAT_R32G32_SFLOAT).offset(28);if(tex&&perspective)va.get(3).location(3).binding(0).format(VK_FORMAT_R32_SFLOAT).offset(36);
                var vi=VkPipelineVertexInputStateCreateInfo.calloc(s).sType$Default().pVertexBindingDescriptions(vb).pVertexAttributeDescriptions(va);var ia=VkPipelineInputAssemblyStateCreateInfo.calloc(s).sType$Default().topology(VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST);
                var vp=VkViewport.calloc(1,s);vp.get(0).set(0,0,x,y,0,1);var sc=VkRect2D.calloc(1,s);sc.get(0).extent().set(x,y);var vs=VkPipelineViewportStateCreateInfo.calloc(s).sType$Default().pViewports(vp).pScissors(sc);
                var rs=VkPipelineRasterizationStateCreateInfo.calloc(s).sType$Default().polygonMode(VK_POLYGON_MODE_FILL).cullMode(VK_CULL_MODE_NONE).frontFace(VK_FRONT_FACE_COUNTER_CLOCKWISE).lineWidth(1);
                var ms=VkPipelineMultisampleStateCreateInfo.calloc(s).sType$Default().rasterizationSamples(VK_SAMPLE_COUNT_1_BIT);var blend=VkPipelineColorBlendAttachmentState.calloc(1,s);blend.get(0).colorWriteMask(15);
                if(blend2D)blend.get(0).blendEnable(true).srcColorBlendFactor(VK_BLEND_FACTOR_SRC_ALPHA).dstColorBlendFactor(VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA).colorBlendOp(VK_BLEND_OP_ADD).srcAlphaBlendFactor(VK_BLEND_FACTOR_ONE).dstAlphaBlendFactor(VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA).alphaBlendOp(VK_BLEND_OP_ADD);
                var bs=VkPipelineColorBlendStateCreateInfo.calloc(s).sType$Default().pAttachments(blend);var ds=VkPipelineDepthStencilStateCreateInfo.calloc(s).sType$Default().depthTestEnable(!blend2D).depthWriteEnable(!blend2D).depthCompareOp(VK_COMPARE_OP_LESS_OR_EQUAL);
                var gp=VkGraphicsPipelineCreateInfo.calloc(1,s);gp.get(0).sType$Default().pStages(stages).pVertexInputState(vi).pInputAssemblyState(ia).pViewportState(vs).pRasterizationState(rs).pMultisampleState(ms).pDepthStencilState(ds).pColorBlendState(bs).layout(layout).renderPass(pass).basePipelineIndex(-1);
                check(vkCreateGraphicsPipelines(d,0,gp,null,p),"vkCreateGraphicsPipelines");pipeline=p.get(0);w.pipelines++;
            }finally{if(vert!=0)vkDestroyShaderModule(d,vert,null);if(frag!=0)vkDestroyShaderModule(d,frag,null);}
        }
        if(format==0)readback=new Buffer(x*y*4,VK_BUFFER_USAGE_TRANSFER_DST_BIT);width=x;height=y;targets++;
    }
    private int validateInput(int x,int y,int count,boolean tex,Payload input,int format)throws IOException{
        dimensions(x,y,true);if(count<1||count>300000||count%3!=0)throw new IllegalArgumentException("Vertex count");if(tex&&texture==null)throw new IllegalStateException("Texture required");
        int bytes=count*(tex?(perspective?10:9):7)*4;if(input.size()!=bytes)throw new IllegalArgumentException("Input size");target(x,y,tex,format);return bytes;
    }
    private void loadVertices(Buffer b,int bytes,boolean tex,Payload input)throws IOException{
        input.read(b.data(bytes));validateVertices(b,bytes,tex);}
    private void validateVertices(Buffer b,int bytes,boolean tex){int stride=tex?(perspective?10:9):7;var f=b.data(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();for(int i=0;i<f.limit();i++){float v=f.get(i);if(!Float.isFinite(v)||(i%stride<7?(v<0||v>1):i%stride==9?(v<1e-12f||v>1e12f):(v< -65536||v>65536)))throw new IllegalArgumentException("Invalid vertex");}
    }
    private void prepare(int x,int y,int count,boolean tex,Payload input,int format)throws IOException{
        int bytes=validateInput(x,y,count,tex,input,format);if(vertices==null||vertices.size<bytes){if(vertices!=null){vertices.close();vertices=null;}vertices=new Buffer(bytes,VK_BUFFER_USAGE_VERTEX_BUFFER_BIT);}loadVertices(vertices,bytes,tex,input);
    }
    private void draw(VkCommandBuffer cmd,long pool,Buffer vertices,int x,int y,int clear,int count,boolean tex,long fb){draw(cmd,pool,vertices,x,y,clear,count,tex,fb,null);}
    private void draw(VkCommandBuffer cmd,long pool,Buffer vertices,int x,int y,int clear,int count,boolean tex,long fb,Buffer indices){
        try(var s=stackPush()){
            var cv=VkClearValue.calloc(2,s);for(int i=0;i<4;i++)cv.get(0).color().float32(i,((clear>>>(24-i*8))&255)/255f);cv.get(1).depthStencil().depth(1);
            var rb=VkRenderPassBeginInfo.calloc(s).sType$Default().renderPass(pass).framebuffer(fb).pClearValues(cv);rb.renderArea().extent().set(x,y);
            if(tex)bindTexture();begin(cmd,pool);vkCmdBeginRenderPass(cmd,rb,VK_SUBPASS_CONTENTS_INLINE);vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,pipeline);if(transformKind!=0)vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,s.longs(texSet,transformSet),null);else if(tex)vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,s.longs(texSet),null);vkCmdBindVertexBuffers(cmd,0,s.longs(vertices.handle),s.longs(0));if(indices==null)vkCmdDraw(cmd,count,1,0,0);else{vkCmdBindIndexBuffer(cmd,indices.handle,0,VK_INDEX_TYPE_UINT32);vkCmdDrawIndexed(cmd,count,1,0,0,0);}vkCmdEndRenderPass(cmd);
        }
    }
    void triangle(int x,int y,int clear,int count,boolean tex,Payload input,Payload output)throws IOException{
        prepare(x,y,count,tex,input,0);draw(cmd,w.pool,vertices,x,y,clear,count,tex,framebuffer);finishReadback(x,y,output);
    }
    void residentDraw(int x,int y,int clear,int format,int vertexId,int vertexCount,int indexId,int count,Payload output)throws IOException{
        dimensions(x,y,true);boolean tex=format!=0;perspective(format==2);if(tex&&texture==null)throw new IllegalStateException("Texture required");
        var vb=userBuffer(vertexId);if(userUsages.get(vertexId)!=0)throw new IllegalArgumentException("Vertex buffer usage");
        int stride=tex?(perspective?10:9):7;int bytes=Math.multiplyExact(vertexCount,stride*4);if(bytes>vb.size)throw new IllegalArgumentException("Vertex buffer range");
        validateVertices(vb,bytes,tex);Buffer ib=null;
        if(indexId!=0){ib=userBuffer(indexId);if(userUsages.get(indexId)!=1||(long)count*4>ib.size)throw new IllegalArgumentException("Index buffer range");var indices=ib.data(count*4).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();for(int i=0;i<count;i++){int index=indices.get(i);if(index<0||index>=vertexCount)throw new IllegalArgumentException("Invalid index");}}
        else if(count!=vertexCount)throw new IllegalArgumentException("Vertex count");
        target(x,y,tex,0);draw(cmd,w.pool,vb,x,y,clear,count,tex,framebuffer,ib);finishReadback(x,y,output);
    }
    void transformedDraw(int x,int y,int clear,int matrixId,int vertexId,int vertexCount,int indexId,int count,Payload output)throws IOException{
        dimensions(x,y,true);if(texture==null)throw new IllegalStateException("Texture required");
        var matrix=userBuffer(matrixId);int kind=userUsages.get(matrixId);if((kind!=2&&kind!=3)||matrix.size<64)throw new IllegalArgumentException("Transform buffer range");
        var m=matrix.data(64).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();for(int i=0;i<16;i++)if(!Float.isFinite(m.get(i)))throw new IllegalArgumentException("Invalid matrix");
        var vb=userBuffer(vertexId);if(userUsages.get(vertexId)!=0||(long)vertexCount*36>vb.size)throw new IllegalArgumentException("Vertex buffer range");
        var v=vb.data(vertexCount*36).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();for(int i=0;i<v.limit();i++){float a=v.get(i);int k=i%9;if(!Float.isFinite(a)||(k<3?Math.abs(a)>1e12f:k<7?a<0||a>1:Math.abs(a)>65536))throw new IllegalArgumentException("Invalid world vertex");}
        Buffer ib=null;if(indexId!=0){ib=userBuffer(indexId);if(userUsages.get(indexId)!=1||(long)count*4>ib.size)throw new IllegalArgumentException("Index buffer range");var indices=ib.data(count*4).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();for(int i=0;i<count;i++){int index=indices.get(i);if(index<0||index>=vertexCount)throw new IllegalArgumentException("Invalid index");}}else if(count!=vertexCount)throw new IllegalArgumentException("Vertex count");
        transform(kind);target(x,y,true,0);bindTransform(matrix);draw(cmd,w.pool,vb,x,y,clear,count,true,framebuffer,ib);finishReadback(x,y,output);
    }
    record Draw(int texture,int matrix,int vertex,int vertices,int index,int count) {}
    static Draw[] decodeBatch(int count,Payload input)throws IOException {
        if(count<1||count>256||input.size()!=count*24L)throw new IllegalArgumentException("Batch size");
        var b=ByteBuffer.wrap(input.readBytes(count*24)).order(ByteOrder.LITTLE_ENDIAN);
        var draws=new Draw[count];for(int i=0;i<count;i++)draws[i]=new Draw(b.getInt(),b.getInt(),b.getInt(),b.getInt(),b.getInt(),b.getInt());return draws;
    }
    private record Prepared(Buffer vb,Buffer ib,Buffer matrix,Resident texture,int count) {}
    private Prepared[] prepareBatch(int format,Draw[] draws){
        if(format<0||format>4)throw new IllegalArgumentException("Batch format");
        waitWindowFrames();if(format>=3)transform(format-1);else perspective(format==2);
        var result=new Prepared[draws.length];long total=0;
        for(int i=0;i<draws.length;i++){
            var a=draws[i];if(a.vertices<1||a.vertices>300000||a.count<1||a.count>300000||a.count%3!=0||(total+=a.count)>300000)throw new IllegalArgumentException("Batch draw count");
            var vb=userBuffer(a.vertex);int bytes=Math.multiplyExact(a.vertices,format==0?28:format==2?40:36);
            if(userUsages.get(a.vertex)!=0||bytes>vb.size)throw new IllegalArgumentException("Vertex buffer range");
            Buffer matrix=null,ib=null;Resident r=null;
            if(format!=0)r=Objects.requireNonNull(resident.get(a.texture),"Unknown texture");else if(a.texture!=-1)throw new IllegalArgumentException("Untextured draw");
            if(format>=3){matrix=userBuffer(a.matrix);if(userUsages.get(a.matrix)!=format-1||matrix.size<64)throw new IllegalArgumentException("Matrix buffer range");
                var m=matrix.data(64).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();for(int k=0;k<16;k++)if(!Float.isFinite(m.get(k)))throw new IllegalArgumentException("Invalid matrix");
                var v=vb.data(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();for(int k=0;k<v.limit();k++){float f=v.get(k);int c=k%9;if(!Float.isFinite(f)||(c<3?Math.abs(f)>1e12f:c<7?f<0||f>1:Math.abs(f)>65536))throw new IllegalArgumentException("Invalid world vertex");}
            }else{if(a.matrix!=0)throw new IllegalArgumentException("Unexpected matrix");validateVertices(vb,bytes,format!=0);}
            if(a.index!=0){ib=userBuffer(a.index);if(userUsages.get(a.index)!=1||(long)a.count*4>ib.size)throw new IllegalArgumentException("Index buffer range");var indices=ib.data(a.count*4).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();for(int k=0;k<a.count;k++){int index=indices.get(k);if(index<0||index>=a.vertices)throw new IllegalArgumentException("Invalid index");}}
            else if(a.count!=a.vertices)throw new IllegalArgumentException("Vertex count");
            result[i]=new Prepared(vb,ib,matrix,r,a.count);
        }return result;
    }
    private final class BatchSets implements AutoCloseable {
        long pool;final long[][] sets;
        BatchSets(Prepared[] draws,int format){sets=new long[draws.length][format==0?0:format<3?1:2];if(format==0)return;
            try(var s=stackPush()){
                int n=draws.length,kinds=format>=3?2:1;var sizes=VkDescriptorPoolSize.calloc(kinds,s);sizes.get(0).type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(n);if(kinds==2)sizes.get(1).type(transformDescriptorType()).descriptorCount(n);
                var p=s.mallocLong(1);check(vkCreateDescriptorPool(d,VkDescriptorPoolCreateInfo.calloc(s).sType$Default().maxSets(n*kinds).pPoolSizes(sizes),null,p),"vkCreateDescriptorPool batch");pool=p.get(0);
                for(int i=0;i<n;i++)try(var q=stackPush()){
                    var layouts=kinds==2?q.longs(texLayout,transformLayout):q.longs(texLayout);var out=q.mallocLong(kinds);check(vkAllocateDescriptorSets(d,VkDescriptorSetAllocateInfo.calloc(q).sType$Default().descriptorPool(pool).pSetLayouts(layouts),out),"vkAllocateDescriptorSets batch");for(int k=0;k<kinds;k++)sets[i][k]=out.get(k);
                    var r=draws[i].texture;var image=VkDescriptorImageInfo.calloc(1,q);image.get(0).sampler(r.sampler()).imageView(r.image().view).imageLayout(VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL);
                    var wr=VkWriteDescriptorSet.calloc(kinds,q);wr.get(0).sType$Default().dstSet(sets[i][0]).dstBinding(0).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1).pImageInfo(image);
                    if(kinds==2){var info=VkDescriptorBufferInfo.calloc(1,q);info.get(0).buffer(draws[i].matrix.handle).offset(0).range(64);wr.get(1).sType$Default().dstSet(sets[i][1]).dstBinding(0).descriptorType(transformDescriptorType()).descriptorCount(1).pBufferInfo(info);}
                    vkUpdateDescriptorSets(d,wr,null);
                }
            }catch(RuntimeException|Error e){close();throw e;}
        }
        public void close(){if(pool!=0){vkDestroyDescriptorPool(d,pool,null);pool=0;}}
    }
    private void recordBatch(VkCommandBuffer command,long pool,int x,int y,int clear,long fb,Prepared[] draws,BatchSets sets){
        try(var s=stackPush()){
            var cv=VkClearValue.calloc(2,s);for(int i=0;i<4;i++)cv.get(0).color().float32(i,((clear>>>(24-i*8))&255)/255f);cv.get(1).depthStencil().depth(1);
            var rb=VkRenderPassBeginInfo.calloc(s).sType$Default().renderPass(pass).framebuffer(fb).pClearValues(cv);rb.renderArea().extent().set(x,y);
            begin(command,pool);vkCmdBeginRenderPass(command,rb,VK_SUBPASS_CONTENTS_INLINE);vkCmdBindPipeline(command,VK_PIPELINE_BIND_POINT_GRAPHICS,pipeline);
            for(int i=0;i<draws.length;i++)try(var q=stackPush()){
                var a=draws[i];if(sets.sets[i].length>0)vkCmdBindDescriptorSets(command,VK_PIPELINE_BIND_POINT_GRAPHICS,layout,0,q.longs(sets.sets[i]),null);
                vkCmdBindVertexBuffers(command,0,q.longs(a.vb.handle),q.longs(0));if(a.ib==null)vkCmdDraw(command,a.count,1,0,0);else{vkCmdBindIndexBuffer(command,a.ib.handle,0,VK_INDEX_TYPE_UINT32);vkCmdDrawIndexed(command,a.count,1,0,0,0);}
            }vkCmdEndRenderPass(command);
        }
    }
    void batchDraw(int x,int y,int clear,int format,Draw[] draws,Payload output)throws IOException{
        dimensions(x,y,true);var prepared=prepareBatch(format,draws);target(x,y,format!=0,0);
        try(var sets=new BatchSets(prepared,format)){recordBatch(cmd,w.pool,x,y,clear,framebuffer,prepared,sets);finishReadback(x,y,output);}
    }
    WindowFrame prepareBatchWindow(int x,int y,int vertexFormat,Draw[] draws,int format)throws IOException{
        dimensions(x,y,true);prepareBatch(vertexFormat,draws);target(x,y,vertexFormat!=0,format);
        var frame=windowFrames[frameCursor];if(frame==null){frame=new WindowFrame();windowFrames[frameCursor]=frame;}frameCursor=(frameCursor+1)%windowFrames.length;frame.await();
        if(frame.depth==null)frame.depth=new Image(x,y,depthFormat,VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);return frame;
    }
    void windowBatchDraw(WindowFrame frame,int x,int y,int clear,int format,Draw[] draws,long view,long finished){
        var prepared=prepareBatch(format,draws);
        try(var sets=new BatchSets(prepared,format);var s=stackPush()){
            var p=s.mallocLong(1);check(vkCreateFramebuffer(d,VkFramebufferCreateInfo.calloc(s).sType$Default().renderPass(pass).pAttachments(s.longs(view,frame.depth.view)).width(x).height(y).layers(1),null,p),"vkCreateFramebuffer batch");frame.framebuffer=p.get(0);
            recordBatch(frame.cmd,frame.pool,x,y,clear,frame.framebuffer,prepared,sets);check(vkEndCommandBuffer(frame.cmd),"vkEndCommandBuffer batch");
            var si=VkSubmitInfo.calloc(s).sType$Default().waitSemaphoreCount(1).pWaitSemaphores(s.longs(frame.acquire)).pWaitDstStageMask(s.ints(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT)).pCommandBuffers(s.pointers(frame.cmd.address())).pSignalSemaphores(s.longs(finished));
            check(vkResetFences(d,frame.fence),"vkResetFences batch");check(vkQueueSubmit(w.queue,si,frame.fence),"vkQueueSubmit batch");frame.pending=true;frame.await();
        }
    }
    private void finishReadback(int x,int y,Payload output)throws IOException{
        try(var s=stackPush()){
            vkCmdCopyImageToBuffer(cmd,color.handle,VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,readback.handle,copy(s,x,y));var b=VkMemoryBarrier.calloc(1,s);b.get(0).sType$Default().srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_HOST_READ_BIT);vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_HOST_BIT,0,b,null,null);submit();
        }output.write(readback.data(x*y*4));
    }
    final class WindowFrame implements AutoCloseable {
        long pool,fence,acquire,framebuffer;
        VkCommandBuffer cmd;
        Buffer vertices;
        Image depth;
        boolean pending;
        WindowFrame(){
            try(var s=stackPush()){
                var p=s.mallocLong(1);check(vkCreateCommandPool(d,VkCommandPoolCreateInfo.calloc(s).sType$Default().queueFamilyIndex(w.family),null,p),"vkCreateCommandPool frame");pool=p.get(0);
                var out=s.mallocPointer(1);check(vkAllocateCommandBuffers(d,VkCommandBufferAllocateInfo.calloc(s).sType$Default().commandPool(pool).level(VK_COMMAND_BUFFER_LEVEL_PRIMARY).commandBufferCount(1),out),"vkAllocateCommandBuffers frame");cmd=new VkCommandBuffer(out.get(0),d);
                check(vkCreateFence(d,VkFenceCreateInfo.calloc(s).sType$Default(),null,p),"vkCreateFence frame");fence=p.get(0);
                check(vkCreateSemaphore(d,VkSemaphoreCreateInfo.calloc(s).sType$Default(),null,p),"vkCreateSemaphore frame acquire");acquire=p.get(0);
            }catch(RuntimeException|Error e){close();throw e;}
        }
        void await(){if(pending){check(vkWaitForFences(d,fence,true,-1L),"vkWaitForFences frame");pending=false;}if(framebuffer!=0){vkDestroyFramebuffer(d,framebuffer,null);framebuffer=0;}}
        public void close(){if(framebuffer!=0){vkDestroyFramebuffer(d,framebuffer,null);framebuffer=0;}if(vertices!=null){vertices.close();vertices=null;}if(depth!=null){depth.close();depth=null;}if(acquire!=0){vkDestroySemaphore(d,acquire,null);acquire=0;}if(fence!=0){vkDestroyFence(d,fence,null);fence=0;}if(pool!=0){vkDestroyCommandPool(d,pool,null);pool=0;}pending=false;}
    }
    void waitWindowFrames(){for(var frame:windowFrames)if(frame!=null)frame.await();}
    void releaseWindowFrames(){for(int i=0;i<windowFrames.length;i++){if(windowFrames[i]!=null){windowFrames[i].close();windowFrames[i]=null;}}frameCursor=0;}
    WindowFrame prepareWindow(int x,int y,int count,boolean tex,Payload input,int format)throws IOException{
        int bytes=validateInput(x,y,count,tex,input,format);int slot=frameCursor;frameCursor=(frameCursor+1)%windowFrames.length;
        var frame=windowFrames[slot];if(frame==null){frame=new WindowFrame();windowFrames[slot]=frame;}frame.await();
        if(frame.depth==null)frame.depth=new Image(x,y,depthFormat,VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT,VK_IMAGE_ASPECT_DEPTH_BIT);
        if(frame.vertices==null||frame.vertices.size<bytes){if(frame.vertices!=null){frame.vertices.close();frame.vertices=null;}frame.vertices=new Buffer(bytes,VK_BUFFER_USAGE_VERTEX_BUFFER_BIT);}
        loadVertices(frame.vertices,bytes,tex,input);return frame;
    }
    void windowDraw(WindowFrame frame,int x,int y,int clear,int count,boolean tex,long view,long finished){
        try(var s=stackPush()){
            var p=s.mallocLong(1);check(vkCreateFramebuffer(d,VkFramebufferCreateInfo.calloc(s).sType$Default().renderPass(pass).pAttachments(s.longs(view,frame.depth.view)).width(x).height(y).layers(1),null,p),"vkCreateFramebuffer window");frame.framebuffer=p.get(0);
            draw(frame.cmd,frame.pool,frame.vertices,x,y,clear,count,tex,frame.framebuffer);check(vkEndCommandBuffer(frame.cmd),"vkEndCommandBuffer window");
            var si=VkSubmitInfo.calloc(s).sType$Default().waitSemaphoreCount(1).pWaitSemaphores(s.longs(frame.acquire)).pWaitDstStageMask(s.ints(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT)).pCommandBuffers(s.pointers(frame.cmd.address())).pSignalSemaphores(s.longs(finished));
            check(vkResetFences(d,frame.fence),"vkResetFences frame");check(vkQueueSubmit(w.queue,si,frame.fence),"vkQueueSubmit window");frame.pending=true;
        }
    }
    private void freeTarget(){
        releaseWindowFrames();textureBound=false;
        if(readback!=null){readback.close();readback=null;}if(pipeline!=0){vkDestroyPipeline(d,pipeline,null);pipeline=0;}if(layout!=0){vkDestroyPipelineLayout(d,layout,null);layout=0;}if(transformPool!=0){vkDestroyDescriptorPool(d,transformPool,null);transformPool=transformSet=0;}if(transformLayout!=0){vkDestroyDescriptorSetLayout(d,transformLayout,null);transformLayout=0;}if(texPool!=0){vkDestroyDescriptorPool(d,texPool,null);texPool=texSet=0;}if(texLayout!=0){vkDestroyDescriptorSetLayout(d,texLayout,null);texLayout=0;}if(framebuffer!=0){vkDestroyFramebuffer(d,framebuffer,null);framebuffer=0;}if(pass!=0){vkDestroyRenderPass(d,pass,null);pass=0;}if(depth!=null){depth.close();depth=null;}if(color!=null){color.close();color=null;}width=height=windowFormat=0;textured=false;
    }
    public void close(){freeTarget();if(vertices!=null){vertices.close();vertices=null;}for(int id:new ArrayList<>(resident.keySet()))freeTextureSlot(id);for(int id:new ArrayList<>(userBuffers.keySet()))freeBuffer(id);custom=null;}
}
