package irkut.vulkan;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import static org.lwjgl.vulkan.VK11.*;
import static org.lwjgl.vulkan.EXTDebugUtils.*;
import static org.lwjgl.vulkan.EXTValidationFeatures.*;

final class Validation implements AutoCloseable {
    private static final String LAYER="VK_LAYER_KHRONOS_validation";
    private final String log=System.getenv("IRK_VULKAN_VALIDATION_LOG");
    private VkDebugUtilsMessengerCallbackEXT callback;
    private long messenger;
    static boolean requested(){return "1".equals(System.getenv("IRK_VULKAN_VALIDATE"));}
    private synchronized void report(String text){
        System.err.println(text);
        if(log!=null&&!log.isBlank())try{Files.writeString(Path.of(log),text+"\n",StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(Exception e){System.err.println("IRK_VK_VALIDATION_LOG_FAILURE "+e);}
    }
    private VkDebugUtilsMessengerCreateInfoEXT info(MemoryStack s){
        return VkDebugUtilsMessengerCreateInfoEXT.calloc(s).sType$Default()
            .messageSeverity(VK_DEBUG_UTILS_MESSAGE_SEVERITY_WARNING_BIT_EXT|VK_DEBUG_UTILS_MESSAGE_SEVERITY_ERROR_BIT_EXT)
            .messageType(VK_DEBUG_UTILS_MESSAGE_TYPE_GENERAL_BIT_EXT|VK_DEBUG_UTILS_MESSAGE_TYPE_VALIDATION_BIT_EXT|VK_DEBUG_UTILS_MESSAGE_TYPE_PERFORMANCE_BIT_EXT)
            .pfnUserCallback(callback);
    }
    void configure(VkInstanceCreateInfo ci,MemoryStack s){
        var n=s.mallocInt(1);LwjglWorker.check(vkEnumerateInstanceLayerProperties(n,null),"vkEnumerateInstanceLayerProperties");
        var layers=VkLayerProperties.calloc(n.get(0),s);LwjglWorker.check(vkEnumerateInstanceLayerProperties(n,layers),"vkEnumerateInstanceLayerProperties");
        boolean found=false;for(int i=0;i<n.get(0);i++)if(LAYER.equals(layers.get(i).layerNameString()))found=true;
        if(!found)throw new IllegalStateException("Requested Vulkan validation layer unavailable");
        ci.ppEnabledLayerNames(s.pointers(s.UTF8(LAYER)));
        PointerBuffer old=ci.ppEnabledExtensionNames();int count=old==null?0:old.remaining();
        var exts=s.mallocPointer(count+2);if(old!=null)for(int i=0;i<count;i++)exts.put(old.get(i));
        exts.put(s.UTF8(VK_EXT_DEBUG_UTILS_EXTENSION_NAME)).put(s.UTF8(VK_EXT_VALIDATION_FEATURES_EXTENSION_NAME)).flip();ci.ppEnabledExtensionNames(exts);
        callback=VkDebugUtilsMessengerCallbackEXT.create((severity,type,data,user)->{
            try{var msg=VkDebugUtilsMessengerCallbackDataEXT.create(data);report("IRK_VK_VALIDATION "+((severity&VK_DEBUG_UTILS_MESSAGE_SEVERITY_ERROR_BIT_EXT)!=0?"ERROR ":"WARNING ")+msg.pMessageString());}
            catch(Throwable error){System.err.println("IRK_VK_VALIDATION_CALLBACK_FAILURE "+error);}
            return VK_FALSE;
        });
        var debug=info(s);var features=VkValidationFeaturesEXT.calloc(s).sType$Default().pEnabledValidationFeatures(s.ints(VK_VALIDATION_FEATURE_ENABLE_SYNCHRONIZATION_VALIDATION_EXT)).pNext(debug.address());ci.pNext(features.address());
    }
    void attach(VkInstance instance,MemoryStack s){
        var out=s.mallocLong(1);LwjglWorker.check(vkCreateDebugUtilsMessengerEXT(instance,info(s),null,out),"vkCreateDebugUtilsMessengerEXT");messenger=out.get(0);report("IRK_VK_VALIDATION ACTIVE sync=true pid="+ProcessHandle.current().pid());
    }
    void detach(VkInstance instance){if(instance!=null&&messenger!=0){vkDestroyDebugUtilsMessengerEXT(instance,messenger,null);messenger=0;}}
    public void close(){if(callback!=null){callback.free();callback=null;}}
}
