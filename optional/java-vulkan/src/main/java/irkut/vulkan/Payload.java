package irkut.vulkan;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

final class Payload {
    private final Path path;
    private final byte[] bytes;
    private final ByteBuffer buffer;
    private Payload(Path path, byte[] bytes, ByteBuffer buffer) { this.path=path; this.bytes=bytes; this.buffer=buffer; }
    static Payload file(Path path) { return new Payload(Objects.requireNonNull(path),null,null); }
    static Payload memory(byte[] bytes) { return new Payload(null,Objects.requireNonNull(bytes),null); }
    static Payload shared(ByteBuffer buffer) { return new Payload(null,null,Objects.requireNonNull(buffer)); }
    long size() throws IOException { return path!=null?Files.size(path):buffer!=null?buffer.remaining():bytes.length; }
    void read(ByteBuffer destination) throws IOException {
        if(path!=null){MappedFiles.read(path,destination);return;}
        if(buffer!=null){if(destination.remaining()!=buffer.remaining())throw new IllegalArgumentException("Input size");destination.put(buffer.duplicate()).flip();return;}
        if(destination.remaining()!=bytes.length)throw new IllegalArgumentException("Input size");
        destination.put(bytes).flip();
    }
    void write(ByteBuffer source) throws IOException {
        if(path!=null){MappedFiles.write(path,source);return;}
        if(buffer!=null){if(source.remaining()!=buffer.remaining())throw new IllegalArgumentException("Output size");buffer.duplicate().put(source);return;}
        if(source.remaining()!=bytes.length)throw new IllegalArgumentException("Output size");
        source.get(bytes);
    }
    byte[] readBytes(int size) throws IOException {
        byte[] result=new byte[size];read(ByteBuffer.wrap(result));return result;
    }
}
