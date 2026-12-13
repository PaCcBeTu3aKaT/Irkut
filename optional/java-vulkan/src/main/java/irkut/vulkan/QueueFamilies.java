package irkut.vulkan;

import static org.lwjgl.vulkan.VK10.*;

final class QueueFamilies {
    private static final int REQUIRED=VK_QUEUE_GRAPHICS_BIT|VK_QUEUE_COMPUTE_BIT;
    static int[] select(int[] flags,boolean[] present){
        if(flags.length!=present.length)throw new IllegalArgumentException("Queue family count");
        int graphics=-1, presentation=-1;
        for(int i=0;i<flags.length;i++){
            if(present[i]&&presentation<0)presentation=i;
            if((flags[i]&REQUIRED)==REQUIRED){
                if(present[i])return new int[]{i,i};
                if(graphics<0)graphics=i;
            }
        }
        return graphics>=0&&presentation>=0?new int[]{graphics,presentation}:null;
    }
}
