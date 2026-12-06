package irkut;

import dense.*;
import иркут.память.*;
import иркут.файлы.Файлы;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.ReadOnlyBufferException;
import java.lang.management.ManagementFactory;
import com.sun.management.ThreadMXBean;
import java.util.NoSuchElementException;

public final class Block2ContainersTest {
    private static int checks;
    private static void check(boolean value) {if(!value)throw new AssertionError("check "+checks);checks++;}
    private static void reject(Class<? extends Throwable> kind,Runnable action) {
        try {action.run();throw new AssertionError("expected "+kind);}
        catch(Throwable ex){if(!kind.isInstance(ex))throw new AssertionError("expected "+kind,ex);checks++;}
    }
    public static void main(String[] args) throws Exception {
        layouts(); maps(); pool(); rings(); allocations();
        System.out.println("Block2 containers: "+checks+" checks passed");
    }
    private static void layouts() {
        Срез<Mixed> escaped;
        try(var a=Арена.локальная(4096);var b=Арена.локальная()) {
            var soa=a.выделить_структуры(Mixed.class,5);
            check(soa.раскладка()==Раскладка.SoA);
            check(soa.размер()==5 && soa.размер_в_байтах()==95);
            var aos=b.выделить(Mixed.class,5,Раскладка.AoS);
            check(aos.размер_в_байтах()==160 && aos.раскладка()==Раскладка.AoS);
            for(int i=0;i<5;i++) {
                var v=new Mixed((byte)(i+1),i+0.25,new Point(i*10,i*20),(short)(i+30));
                soa.установить(i,v);aos.установить(i,v);
                check(soa.получить(i).equals(aos.получить(i)));
            }
            var slice=soa.срез(1,3);escaped=slice;
            check(slice.размер_в_байтах()==57 && slice.раскладка()==Раскладка.SoA);
            slice.установить_целое32(1,"point.y",77);
            check(soa.получить_целое32(2,"point.y")==77);
            check(soa.получить_целое32(2,"point.x")==20);
            check(soa.получить(2).getPoint().getY()==77);
            var c=slice.скопировать_в(b,Раскладка.AoS);
            check(c.размер_в_байтах()==96 && c.получить(1).equals(slice.получить(1)));
            var d=c.скопировать_в(b,Раскладка.SoA);
            check(d.получить(1).equals(c.получить(1)) && d.размер_в_байтах()==57);
            var e=d.скопировать_в(b);
            check(e.раскладка()==Раскладка.SoA && e.получить(1).equals(d.получить(1)));
            d.установить_дробное64(0,"value",-4.5);
            check(e.получить_дробное64(0,"value")==1.25);
            check(slice.получить_дробное64(0,"value")==1.25);
            int n=0;for(var v:slice){check(v.equals(slice.получить(n)));n++;}check(n==3);
            var it=slice.iterator();while(it.hasNext())it.next();reject(NoSuchElementException.class,it::next);
            reject(IndexOutOfBoundsException.class,()->slice.получить(-1));
            reject(IndexOutOfBoundsException.class,()->slice.получить_целое32(3,"point.y"));
            reject(IndexOutOfBoundsException.class,()->slice.срез(2,2));
            reject(IllegalArgumentException.class,()->slice.получить_целое64(0,"point.y"));
            reject(IllegalArgumentException.class,()->slice.получить_целое32(0,"bad"));
            reject(IllegalArgumentException.class,()->slice.получить_целое32(0));
            var empty=a.выделить_структуры(Mixed.class,0,Раскладка.SoA);
            check(empty.размер()==0 && empty.размер_в_байтах()==0 && !empty.iterator().hasNext());
            check(empty.срез(0,0).скопировать_в(b,Раскладка.AoS).размер()==0);
            reject(ArithmeticException.class,()->a.выделить_структуры(Mixed.class,Long.MAX_VALUE,Раскладка.SoA));
            reject(IllegalArgumentException.class,()->a.выделить_структуры(Mixed.class,-1,Раскладка.SoA));
            var all=a.выделить_структуры(All.class,1,Раскладка.SoA);
            all.установить(0,new All((byte)-3,(short)-4,'я',100000,Long.MAX_VALUE,Float.NaN,-0.0,true));
            check(all.получить_байт(0,"a")==-3);check(all.получить_целое16(0,"b")==-4);check(all.получить_символ(0,"c")=='я');
            check(all.получить_целое32(0,"d")==100000);check(all.получить_целое64(0,"e")==Long.MAX_VALUE);
            check(Float.isNaN(all.получить_дробное32(0,"f")));check(Double.doubleToLongBits(all.получить_дробное64(0,"g"))==Long.MIN_VALUE);check(all.получить_логическое(0,"h"));
            check(all.скопировать_в(b,Раскладка.AoS).получить(0).equals(all.получить(0)));
            var prim=a.выделить(int.class,2);prim.установить_целое32(0,1234);check(prim.получить_целое32(0)==1234);
        }
        reject(IllegalStateException.class,()->escaped.получить_целое32(0,"point.y"));
        reject(IllegalStateException.class,()->escaped.получить(0));
        try(var small=Арена.локальная(16)) {
            reject(IndexOutOfBoundsException.class,()->small.выделить_структуры(Mixed.class,5,Раскладка.SoA));
            check(small.выделить_целое64(2).размер()==2);
        }
    }
    private static void maps() throws Exception {
        Path file=Files.createTempFile("irkut-mmap",".bin");
        try {
            Files.write(file,new byte[]{1,2,3,4,5,6});
            Буфер<Byte> escaped;
            try(var a=Арена.локальная()) {
                var view=Файлы.отобразить(a,file.toString(),1,4,true);escaped=view;
                check(view.размер()==4 && view.получить_байт(0)==2);
                view.срез(1,2).установить_байт(0,(byte)88);
                check(view.получить_байт(1)==88);
                view.синхронизировать_файл();
                check(Files.readAllBytes(file)[2]==88);
                var ro=a.отобразить_файл(file.toString(),0,6,false);
                check(ro.получить_байт(2)==88);
                reject(IllegalArgumentException.class,()->ro.установить_байт(0,(byte)0));
                var copy=ro.скопировать_в(a);copy.установить_байт(2,(byte)9);check(ro.получить_байт(2)==88);
                reject(IllegalStateException.class,copy::синхронизировать_файл);
            }
            reject(IllegalStateException.class,()->escaped.получить_байт(0));
            check(Files.readAllBytes(file)[2]==88);
            try(var a=Арена.локальная()) {
                try {a.отобразить_файл(file.toString(),5,2,false);throw new AssertionError();}catch(IllegalArgumentException expected){checks++;}
                try {a.отобразить_файл(file.toString(),Long.MAX_VALUE,2,false);throw new AssertionError();}catch(ArithmeticException expected){checks++;}
            }
        } finally {Files.deleteIfExists(file);}
    }
    private static void pool() {
        var p=new Пул<Object>(2,Object::new);check(p.свободно()==2 && p.ёмкость()==2);
        var x=p.взять();var y=p.взять();check(x!=y && p.свободно()==0);
        reject(IllegalStateException.class,p::взять);reject(IllegalStateException.class,p::сбросить);
        reject(IllegalArgumentException.class,()->p.освободить(new Object()));
        p.освободить(x);reject(IllegalArgumentException.class,()->p.освободить(x));
        check(p.взять()==x);p.освободить(x);p.освободить(y);p.сбросить();check(p.свободно()==2);
        reject(IllegalArgumentException.class,()->new Пул<>(2,()->x));
        reject(NullPointerException.class,()->new Пул<>(1,()->null));
        reject(IllegalArgumentException.class,()->new Пул<>(-1,Object::new));
    }
    private static void rings() {
        var ring=new КольцевойБуфер<Object>(2);Object x=new Object(),y=new Object(),z=new Object();
        check(ring.пустой() && ring.ёмкость()==2);reject(NoSuchElementException.class,ring::извлечь);
        check(ring.добавить(x) && ring.добавить(y) && ring.полный() && !ring.добавить(z));
        check(ring.первый()==x && ring.извлечь()==x && ring.добавить(z));check(ring.извлечь()==y && ring.извлечь()==z);
        check(ring.пустой());ring.добавить(x);ring.сбросить();check(ring.размер()==0);
        reject(NullPointerException.class,()->ring.добавить(null));
        reject(IllegalArgumentException.class,()->new КольцевойБуфер<>(0));
        try(var a=Арена.локальная()) {
            var q=new КольцевойБуфер<Integer>(a.выделить_целое32(2));
            check(q.добавить_целое32(1234) && q.добавить_целое32(5678));check(!q.добавить_целое32(42));
            check(q.первый_целое32()==1234 && q.извлечь_целое32()==1234 && q.добавить_целое32(999));
            check(q.извлечь_целое32()==5678 && q.извлечь_целое32()==999 && q.пустой());
            check(q.добавить(44) && q.извлечь()==44);
            reject(IllegalArgumentException.class,()->q.добавить_целое64(5));check(q.пустой());
            var d=new КольцевойБуфер<Double>(a.выделить_дробное64(1));check(d.добавить_дробное64(-0.0) && Double.doubleToLongBits(d.извлечь_дробное64())==Long.MIN_VALUE);
            var s=new КольцевойБуфер<Mixed>(a.выделить_структуры(Mixed.class,1,Раскладка.SoA));var v=new Mixed((byte)2,3.0,new Point(4,5),(short)6);check(s.добавить(v) && s.извлечь().equals(v));
        }
    }
    private static volatile Object sink;
    private static volatile long sum;
    private static void hot(Пул<Object> p,КольцевойБуфер<Object> q,КольцевойБуфер<Integer> n,Буфер<Mixed> b,int rounds) {
        long s=0;
        for(int i=0;i<rounds;i++) {
            Object v=p.взять();q.добавить(v);sink=q.извлечь();p.освободить(v);
            n.добавить_целое32(i);s+=n.извлечь_целое32();
            b.установить_целое32(0,"point.y",i);s+=b.получить_целое32(0,"point.y");
        }
        sum=s;
    }
    private static void allocations() {
        if(!(ManagementFactory.getThreadMXBean() instanceof ThreadMXBean bean) || !bean.isThreadAllocatedMemorySupported()) {System.out.println("Allocation measurement unavailable");return;}
        bean.setThreadAllocatedMemoryEnabled(true);
        try(var a=Арена.локальная()) {
            var p=new Пул<Object>(8,Object::new);var q=new КольцевойБуфер<Object>(8);var n=new КольцевойБуфер<Integer>(a.выделить_целое32(8));var b=a.выделить_структуры(Mixed.class,1,Раскладка.SoA);
            for(int i=0;i<12;i++)hot(p,q,n,b,100000);
            long id=Thread.currentThread().threadId();
            long before=bean.getThreadAllocatedBytes(id);hot(p,q,n,b,1000000);long delta=bean.getThreadAllocatedBytes(id)-before;
            System.out.println("Allocation measurement: "+delta+" bytes / 1000000 hot iterations");
            check(sum==999999000000L);
            check(delta==0);
        }
    }
}
