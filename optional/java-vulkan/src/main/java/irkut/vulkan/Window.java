package irkut.vulkan;

import org.lwjgl.vulkan.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.glfw.GLFWVulkan.*;
import static org.lwjgl.vulkan.VK11.*;
import static org.lwjgl.vulkan.KHRSurface.*;
import static org.lwjgl.vulkan.KHRSwapchain.*;

final class Window implements AutoCloseable {
    private static final long LIMIT=4194304;
    private long handle;
    long surface;
    private VkInstance instance;
    private LwjglWorker worker;
    private long swapchain;
    private long[] views=new long[0],finished=new long[0];
    private int width,height,swapWidth,swapHeight,format;
    private boolean open=true,visible,dirty;
    private long frames,swaps;
    private static void check(int result,String op){LwjglWorker.check(result,op);}
    private static void size(int w,int h){if(w<1||h<1||w>8192||h>8192||(long)w*h>LIMIT)throw new IllegalArgumentException("Window size");}
    Window(int w,int h){
        size(w,h);
        if(System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("linux"))glfwInitHint(GLFW_PLATFORM,GLFW_PLATFORM_X11);
        if(!glfwInit())throw new IllegalStateException("glfwInit failed");
        try{
            if(!glfwVulkanSupported())throw new IllegalStateException("GLFW Vulkan unavailable");
            glfwDefaultWindowHints();glfwWindowHint(GLFW_CLIENT_API,GLFW_NO_API);glfwWindowHint(GLFW_RESIZABLE,GLFW_TRUE);glfwWindowHint(GLFW_VISIBLE,GLFW_FALSE);
            handle=glfwCreateWindow(w,h,"Irkut Vulkan",0,0);if(handle==0)throw new IllegalStateException("glfwCreateWindow failed");
            glfwSetWindowPos(handle,0,0);glfwShowWindow(handle);width=w;height=h;update();
        }catch(RuntimeException|Error e){close();throw e;}
    }
    void surface(VkInstance i){instance=i;try(var s=stackPush()){var p=s.mallocLong(1);check(glfwCreateWindowSurface(i,handle,null,p),"glfwCreateWindowSurface");surface=p.get(0);}}
    void attach(LwjglWorker w){worker=w;}
    void update(){
        glfwPollEvents();if(glfwWindowShouldClose(handle))open=false;
        try(var s=stackPush()){var x=s.mallocInt(1);var y=s.mallocInt(1);glfwGetFramebufferSize(handle,x,y);if(x.get(0)>0&&y.get(0)>0){width=x.get(0);height=y.get(0);}visible=open&&x.get(0)>0&&y.get(0)>0&&glfwGetWindowAttrib(handle,GLFW_VISIBLE)==GLFW_TRUE&&glfwGetWindowAttrib(handle,GLFW_ICONIFIED)==GLFW_FALSE;}
    }
    void resize(int w,int h){size(w,h);update();if(!open)return;glfwSetWindowSize(handle,w,h);for(int i=0;i<50;i++){update();if(width==w&&height==h||!visible)break;glfwWaitEventsTimeout(.01);}}
    void status(){System.out.printf(Locale.ROOT,"WINDOW %d %d %d %d %d %d%n",open?1:0,visible?1:0,width,height,frames,swaps);System.out.flush();}
    private void destroySwapchain(){
        if(worker==null)return;var d=worker.device;
        for(long v:views)if(v!=0)vkDestroyImageView(d,v,null);
        for(long sem:finished)if(sem!=0)vkDestroySemaphore(d,sem,null);
        views=new long[0];finished=new long[0];if(swapchain!=0){vkDestroySwapchainKHR(d,swapchain,null);swapchain=0;}
    }
    private boolean recreate(Graphics g){
        var d=worker.device;var physical=worker.physical;
        try(var s=stackPush()){
            var caps=VkSurfaceCapabilitiesKHR.calloc(s);check(vkGetPhysicalDeviceSurfaceCapabilitiesKHR(physical,surface,caps),"vkGetPhysicalDeviceSurfaceCapabilitiesKHR");
            int x=caps.currentExtent().width(),y=caps.currentExtent().height();
            if(x==-1){x=Math.max(caps.minImageExtent().width(),Math.min(width,caps.maxImageExtent().width()));y=Math.max(caps.minImageExtent().height(),Math.min(height,caps.maxImageExtent().height()));}
            if(x==0||y==0)return false;size(x,y);
            if((caps.supportedUsageFlags()&VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT)==0)throw new IllegalStateException("Swapchain color attachment unsupported");
            var n=s.mallocInt(1);check(vkGetPhysicalDeviceSurfaceFormatsKHR(physical,surface,n,null),"vkGetPhysicalDeviceSurfaceFormatsKHR");if(n.get(0)<1||n.get(0)>1024)throw new IllegalStateException("Surface format count");
            var formats=VkSurfaceFormatKHR.calloc(n.get(0),s);check(vkGetPhysicalDeviceSurfaceFormatsKHR(physical,surface,n,formats),"vkGetPhysicalDeviceSurfaceFormatsKHR");
            int selected=-1,space=VK_COLOR_SPACE_SRGB_NONLINEAR_KHR;
            for(int i=0;i<n.get(0);i++){var f=formats.get(i);if(f.colorSpace()!=space)continue;if(f.format()==VK_FORMAT_B8G8R8A8_UNORM||f.format()==VK_FORMAT_R8G8B8A8_UNORM||f.format()==VK_FORMAT_UNDEFINED){selected=f.format()==VK_FORMAT_UNDEFINED?VK_FORMAT_B8G8R8A8_UNORM:f.format();break;}}
            if(selected<0)throw new IllegalStateException("RGBA/BGRA UNORM surface required");
            int images=caps.minImageCount()+1;if(caps.maxImageCount()!=0)images=Math.min(images,caps.maxImageCount());
            int alpha=(caps.supportedCompositeAlpha()&VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR)!=0?VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR:Integer.lowestOneBit(caps.supportedCompositeAlpha());
            check(vkDeviceWaitIdle(d),"vkDeviceWaitIdle recreate");g.releaseWindowFrames();destroySwapchain();
            var ci=VkSwapchainCreateInfoKHR.calloc(s).sType$Default().surface(surface).minImageCount(images).imageFormat(selected).imageColorSpace(space).imageArrayLayers(1).imageUsage(VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT).imageSharingMode(VK_SHARING_MODE_EXCLUSIVE).preTransform(caps.currentTransform()).compositeAlpha(alpha).presentMode(VK_PRESENT_MODE_FIFO_KHR).clipped(true);ci.imageExtent().set(x,y);
            if(worker.family!=worker.presentFamily)ci.imageSharingMode(VK_SHARING_MODE_CONCURRENT).pQueueFamilyIndices(s.ints(worker.family,worker.presentFamily));
            var p=s.mallocLong(1);check(vkCreateSwapchainKHR(d,ci,null,p),"vkCreateSwapchainKHR");swapchain=p.get(0);
            check(vkGetSwapchainImagesKHR(d,swapchain,n,null),"vkGetSwapchainImagesKHR");if(n.get(0)<1||n.get(0)>1024)throw new IllegalStateException("Swapchain image count");var handles=s.mallocLong(n.get(0));check(vkGetSwapchainImagesKHR(d,swapchain,n,handles),"vkGetSwapchainImagesKHR");views=new long[n.get(0)];finished=new long[n.get(0)];
            for(int i=0;i<views.length;i++){
                var vi=VkImageViewCreateInfo.calloc(s).sType$Default().image(handles.get(i)).viewType(VK_IMAGE_VIEW_TYPE_2D).format(selected);vi.subresourceRange().set(VK_IMAGE_ASPECT_COLOR_BIT,0,1,0,1);check(vkCreateImageView(d,vi,null,p),"vkCreateImageView swapchain");views[i]=p.get(0);
                check(vkCreateSemaphore(d,VkSemaphoreCreateInfo.calloc(s).sType$Default(),null,p),"vkCreateSemaphore present");finished[i]=p.get(0);
            }
            format=selected;swapWidth=x;swapHeight=y;dirty=false;swaps++;return true;
        }
    }
    void present(Graphics g,int clear,int count,boolean tex,Payload input)throws IOException{
        presentImpl(g,clear,count,tex,input,-1,null);
    }
    void presentBatch(Graphics g,int clear,int vertexFormat,Graphics.Draw[] draws)throws IOException{
        presentImpl(g,clear,0,false,null,vertexFormat,draws);
    }
    private void presentImpl(Graphics g,int clear,int count,boolean tex,Payload input,int vertexFormat,Graphics.Draw[] draws)throws IOException{
        update();if(!open||!visible)return;size(width,height);var d=worker.device;
        for(int attempt=0;attempt<2;attempt++){
            if(swapchain==0||dirty||width!=swapWidth||height!=swapHeight)if(!recreate(g))return;
            try(var s=stackPush()){
                var frame=draws==null?g.prepareWindow(swapWidth,swapHeight,count,tex,input,format):g.prepareBatchWindow(swapWidth,swapHeight,vertexFormat,draws,format);
                var idx=s.mallocInt(1);int result=vkAcquireNextImageKHR(d,swapchain,5_000_000_000L,frame.acquire,0,idx);
                if(result==VK_ERROR_OUT_OF_DATE_KHR){dirty=true;update();if(!visible)return;continue;}
                if(result==VK_TIMEOUT||result==VK_NOT_READY)return;
                if(result==VK_SUBOPTIMAL_KHR)dirty=true;else check(result,"vkAcquireNextImageKHR");
                int i=idx.get(0);if(draws==null)g.windowDraw(frame,swapWidth,swapHeight,clear,count,tex,views[i],finished[i]);else g.windowBatchDraw(frame,swapWidth,swapHeight,clear,vertexFormat,draws,views[i],finished[i]);
                var pi=VkPresentInfoKHR.calloc(s).sType$Default().pWaitSemaphores(s.longs(finished[i])).swapchainCount(1).pSwapchains(s.longs(swapchain)).pImageIndices(idx);
                result=vkQueuePresentKHR(worker.presentQueue,pi);
                if(result==VK_SUCCESS||result==VK_SUBOPTIMAL_KHR){frames++;if(result==VK_SUBOPTIMAL_KHR)dirty=true;}else if(result==VK_ERROR_OUT_OF_DATE_KHR)dirty=true;else check(result,"vkQueuePresentKHR");
                return;
            }
        }
    }
    void releaseDevice(){if(worker!=null){destroySwapchain();worker=null;}}
    public void close(){if(surface!=0){vkDestroySurfaceKHR(instance,surface,null);surface=0;}if(handle!=0){glfwDestroyWindow(handle);handle=0;}glfwTerminate();}
}
