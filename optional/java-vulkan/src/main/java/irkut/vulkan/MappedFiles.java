package irkut.vulkan;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;

final class MappedFiles {
    private MappedFiles() {}
    static void read(Path path, ByteBuffer destination) throws IOException {
        try (var channel=FileChannel.open(path,StandardOpenOption.READ)) {
            int expected=destination.remaining();
            if(channel.size()!=expected)throw new IllegalArgumentException("Input size");
            while(destination.hasRemaining()){
                if(channel.read(destination)<0)throw new EOFException("Input size changed");
            }
            if(channel.size()!=expected)throw new IllegalArgumentException("Input size changed");
            destination.flip();
        }
    }
    static void write(Path path, ByteBuffer source) throws IOException {
        try(var channel=FileChannel.open(path,StandardOpenOption.CREATE,StandardOpenOption.WRITE,StandardOpenOption.TRUNCATE_EXISTING)){
            while(source.hasRemaining())channel.write(source);
        }
    }
}
