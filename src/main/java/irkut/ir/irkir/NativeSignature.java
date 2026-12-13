package irkut.ir.irkir;

import irkut.semantic.SemanticAnalyzer.FunctionSymbol;
import irkut.source.DiagnosticException;

public final class NativeSignature {
    private NativeSignature() {}
    public static void verify(FunctionSymbol fn, java.util.function.Predicate<String> dense) {
        var syntax=fn.syntax;
        var spec=syntax.nativeSpec;
        var result=IrType.fromSemantic(fn.returnType,fn.returnClass);
        boolean pointerResult=result.descriptor().equals("Ljava/lang/foreign/MemorySegment;");
        boolean denseResult=!result.nullable() && result.className()!=null && dense.test(result.className());
        boolean borrowedResult=spec.pointerSource()>=0;
        if((spec.globalPointer()&&borrowedResult)||((spec.globalPointer()||borrowedResult)!=pointerResult)||(pointerResult&&result.nullable()))
            fail(fn,"Возврат указателя требует непустой MemorySegment и один контракт: глобальный_результат или результат_из");
        if(borrowedResult){
            int i=spec.pointerSource();
            if(i>=fn.parameters.size())fail(fn,"Некорректный индекс источника указателя");
            String desc=IrType.fromSemantic(fn.parameters.get(i),syntax.parameters.get(i).resolvedTypeName).descriptor();
            if(!java.util.Set.of("Ljava/lang/foreign/MemorySegment;","Lиркут/память/Буфер;","Lиркут/память/Срез;").contains(desc)||!spec.borrowed()||spec.critical())
                fail(fn,"результат_из требует заимствованный непрерывный Буфер, Срез или MemorySegment без critical");
        }
        if(!spec.criticalSpecified()&&knownLeaf(fn)){
            spec=new irkut.ast.Ast.NativeSpec(spec.library(),spec.symbol(),true,spec.borrowed(),spec.globalPointer(),spec.pointerSource(),false);
            syntax.nativeSpec=spec;
        }
        if(result.kind()!=IrType.Kind.VOID && !result.isPrimitive() && !pointerResult && !denseResult)fail(fn,"Результат FFI должен быть примитивом, плотной структурой, MemorySegment с глобальным временем жизни или ничего");
        if(denseResult && spec.critical())fail(fn,"Передача структур по значению не поддерживает critical");
        for(int i=0;i<fn.parameters.size();i++) {
            var p=syntax.parameters.get(i);
            var type=IrType.fromSemantic(fn.parameters.get(i),p.resolvedTypeName);
            if(type.isPrimitive())continue;
            if(!type.nullable() && type.className()!=null && dense.test(type.className())) {
                if(spec.critical())fail(fn,"Передача структур по значению не поддерживает critical");
                continue;
            }
            String desc=type.descriptor();
            boolean array=desc.matches("\\[[BSIJFDC]");
            boolean callback=desc.equals("Lиркут/память/Колбэк;");
            boolean asyncCallback=desc.equals("Lиркут/память/АсинхронныйКолбэк;");
            boolean pointer=desc.equals("Ljava/lang/foreign/MemorySegment;") || desc.equals("Lиркут/память/Буфер;") || desc.equals("Lиркут/память/Срез;") || callback || asyncCallback;
            if(type.nullable() || !(array||pointer))fail(fn,"Недопустимый параметр FFI: "+p.name+" (примитив, примитивный массив, Буфер, Срез, MemorySegment или Колбэк/АсинхронныйКолбэк)");
            if(!spec.borrowed()&&!asyncCallback)fail(fn,"Параметры-указатели требуют @внешний(заимствует = истина): нативная функция не должна сохранять адрес после вызова");
            if(array && !spec.critical())fail(fn,"Массив JVM требует явно указанного критический = истина");
            if((callback||asyncCallback) && spec.critical())fail(fn,"Критический вызов не может вызывать Java-колбэк");
        }
    }
    private static boolean knownLeaf(FunctionSymbol fn){
        var spec=fn.syntax.nativeSpec;
        var types=fn.parameters;
        var result=fn.returnType;
        if(spec.library().equals("c")&&spec.symbol().equals("abs"))
            return result==irkut.semantic.SemanticAnalyzer.Type.INT&&types.equals(java.util.List.of(result));
        if(!spec.library().equals("m"))return false;
        String symbol=spec.symbol();
        boolean f32=symbol.endsWith("f");
        if(f32)symbol=symbol.substring(0,symbol.length()-1);
        var expected=f32?irkut.semantic.SemanticAnalyzer.Type.FLOAT:irkut.semantic.SemanticAnalyzer.Type.DOUBLE;
        if(result!=expected)return false;
        if(symbol.equals("fma"))return types.equals(java.util.List.of(expected,expected,expected));
        return java.util.Set.of("sqrt","fabs","ceil","floor").contains(symbol)&&types.equals(java.util.List.of(expected));
    }
    private static void fail(FunctionSymbol fn,String message) {
        var t=fn.syntax.token;
        throw new DiagnosticException("ИРК-FFI-0001",fn.syntax.sourceFile,t.startByte(),t.endByte(),t.line(),t.column(),t.endLine(),t.endColumn(),message);
    }
}
