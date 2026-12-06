package irkut;

import irkut.ir.irkir.DominatorTree;
import irkut.ir.irkir.IrPrinter;
import irkut.ir.irkir.IrType;
import irkut.ir.irkir.IrVerifier;
import irkut.ir.irkir.LinearScanSlotAllocator;
import irkut.ir.irkir.LoopTree;
import irkut.ir.irkir.Mir;
import irkut.interop.JavaInterop;
import java.lang.classfile.Attribute;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.CodeModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.attribute.LineNumberTableAttribute;
import java.lang.classfile.attribute.LocalVariableTableAttribute;
import java.lang.classfile.attribute.LocalVariableInfo;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.LookupSwitchInstruction;
import java.lang.classfile.instruction.TableSwitchInstruction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Автономный набор тестов Блока 1 (JDK 27, Class-File API JEP 484, ИРК-IR HIR->MIR->LIR).
 */
public final class Block1VerificationTest {
    public static void main(String[] args) throws Exception {
        testLengauerTarjanDominators();
        testLinearScanSlotAllocator();
        testIrVerifierCatchesBrokenSsa();
        testIrVerifierRejectsMixedPhiTypes();
        testEndToEndCompilerAndClassModel();
        testLocalVariableRangesAndMirScalarization();
        testJavaEnumSwitchAndProfileValidation();
        System.out.println("Block1VerificationTest: все проверки пройдены.");
    }

    private static void testLengauerTarjanDominators() {
        List<List<Integer>> succs = List.of(
            List.of(1, 2),
            List.of(3),
            List.of(3),
            List.of()
        );
        List<List<Integer>> preds = List.of(
            List.of(),
            List.of(0),
            List.of(0),
            List.of(1, 2)
        );
        DominatorTree dom = DominatorTree.compute(4, 0, succs, preds);
        assertTrue(dom.dominates(0, 3), "0 must dominate 3");
        assertTrue(!dom.dominates(1, 3), "1 must not dominate 3");
        assertTrue(dom.immediateDominator(3) == 0, "idom(3) must be 0");
        assertTrue(dom.dominanceFrontier(1).contains(3), "DF(1) must contain 3");
        assertTrue(dom.dominanceFrontier(2).contains(3), "DF(2) must contain 3");
    }

    private static void testLinearScanSlotAllocator() {
        Mir.Block entry = new Mir.Block(0, "entry");
        Mir.Value p0 = new Mir.Value(0, IrType.INT, "p0");
        Mir.Value v1 = new Mir.Value(1, IrType.LONG, "wide");
        Mir.Value v2 = new Mir.Value(2, IrType.INT, "narrow");
        entry.instructions.add(new Mir.ConstInstr(1, v1, 42L));
        entry.instructions.add(new Mir.ConstInstr(2, v2, 7));
        entry.terminator = new Mir.ReturnTerm(3, p0);

        Mir.Function fn = new Mir.Function("testAlloc", null, true, false, List.of(p0), IrType.INT, List.of(entry), 0, 3, List.of(), null);
        fn.loopTree = LoopTree.analyze(1, DominatorTree.compute(1, 0, List.of(List.of()), List.of(List.of())), List.of(List.of()), List.of(List.of()));
        var alloc = new LinearScanSlotAllocator().allocate(fn);
        assertTrue(alloc.valueToSlot().get(0) == 0, "param slot 0");
        assertTrue(alloc.valueToSlot().get(1) == 1, "long slot 1..2");
        assertTrue(alloc.valueToSlot().get(2) == 1, "dead long slots may be reused");
    }

    private static void testIrVerifierCatchesBrokenSsa() {
        Mir.Block entry = new Mir.Block(0, "entry");
        Mir.Value undefined = new Mir.Value(99, IrType.INT, "undef");
        entry.terminator = new Mir.ReturnTerm(1, undefined);
        Mir.Function broken = new Mir.Function("broken", null, true, false, List.of(), IrType.INT, List.of(entry), 0, 100, List.of(), null);
        Mir.Module mod = new Mir.Module("test", "test.irk", "Test", List.of(broken));
        assertTrue(!IrVerifier.verify(mod).isEmpty(), "IrVerifier must reject undefined SSA value");
    }

    private static void testIrVerifierRejectsMixedPhiTypes() {
        Mir.Block entry = new Mir.Block(0, "entry");
        Mir.Block left = new Mir.Block(1, "left");
        Mir.Block right = new Mir.Block(2, "right");
        Mir.Block join = new Mir.Block(3, "join");
        Mir.Value cond = new Mir.Value(0, IrType.BOOL, "cond");
        Mir.Value integer = new Mir.Value(1, IrType.INT, "integer");
        Mir.Value real = new Mir.Value(2, IrType.FLOAT, "real");
        Mir.Value merged = new Mir.Value(3, IrType.INT, "merged");
        entry.terminator = new Mir.BranchTerm(1, cond, 1, 2);
        left.predecessors.add(0); right.predecessors.add(0);
        left.instructions.add(new Mir.ConstInstr(2, integer, 10));
        right.instructions.add(new Mir.ConstInstr(3, real, 1.5f));
        left.terminator = new Mir.JumpTerm(2, 3);
        right.terminator = new Mir.JumpTerm(3, 3);
        join.predecessors.addAll(List.of(1, 2));
        join.phis.add(new Mir.Phi(merged, "x", java.util.Map.of(1, integer, 2, real)));
        join.terminator = new Mir.ReturnTerm(4, merged);
        Mir.Function fn = new Mir.Function("mixedPhi", null, true, false, List.of(cond), IrType.INT,
            List.of(entry, left, right, join), 0, 4, List.of(), null);
        assertTrue(IrVerifier.verifyFunction(fn).stream().anyMatch(v -> v.message().contains("тип входа phi")),
            "IrVerifier must reject i32/f32 phi inputs even when both definitions dominate their edge");
    }

    private static void testEndToEndCompilerAndClassModel() throws Exception {
        Path tmp = Files.createTempDirectory("irkut-block1-test-");
        Path src = tmp.resolve("ТестБлок1.irk");
        String code = String.join("\n",
            "модуль демо.блок1",
            "",
            "функция классифицировать(код: целое32): строка {",
            "    вернуть выбор (код) {",
            "        1 -> \"один\"",
            "        2 -> \"два\"",
            "        3 -> \"три\"",
            "        иначе -> \"иное\"",
            "    }",
            "}",
            "",
            "функция приветствие(имя: строка, год: целое32): строка = ф\"Привет, {имя} ({год})!\"",
            "",
            "класс Точка {",
            "    свойство x: целое32 пусть",
            "    свойство y: целое32 перем = 10",
            "    создать(x: целое32) {",
            "        это.x = x",
            "    }",
            "    функция сумма(): целое32 {",
            "        перем акк: целое32 = это.x",
            "        для i в 1..3 {",
            "            акк += i",
            "        }",
            "        вернуть акк + это.y",
            "    }",
            "}",
            "",
            "пусть т = новый Точка(5)",
            "вывести(классифицировать(2))",
            "вывести(приветствие(\"Иркут\", 2026))",
            "вывести(т.сумма())"
        );
        Files.writeString(src, code, StandardCharsets.UTF_8);

        Compiler compiler = new Compiler();
        Compiler.Compiled compiled = compiler.compile(src, tmp, true);

        assertTrue(compiled.hirModule() != null, "HIR module must be present");
        assertTrue(compiled.mirModule() != null, "MIR module must be present");
        assertTrue(compiled.lirModule() != null, "JVM-LIR module must be present");
        assertTrue(IrPrinter.dumpMir(compiled.mirModule()).contains("SwitchTerm"), "MIR must contain switch");

        ClassModel entryModel = java.lang.classfile.ClassFile.of().parse(compiled.classBytes());
        assertTrue(entryModel.majorVersion() >= 65, "Class version must be modern JVM");

        boolean foundLineNumberTable = false;
        boolean foundLocalVarTable = false;
        boolean foundTableSwitch = false;
        boolean foundConcatWithConstants = false;

        for (MethodModel mm : entryModel.methods()) {
            Optional<CodeModel> codeOpt = mm.code();
            if (codeOpt.isEmpty()) continue;
            CodeModel cm = codeOpt.get();
            for (Attribute<?> attr : cm.attributes()) {
                if (attr instanceof LineNumberTableAttribute lnt && !lnt.lineNumbers().isEmpty()) {
                    foundLineNumberTable = true;
                }
                if (attr instanceof LocalVariableTableAttribute lvt && !lvt.localVariables().isEmpty()) {
                    foundLocalVarTable = true;
                }
            }
            for (CodeElement el : cm) {
                if (el instanceof TableSwitchInstruction || el instanceof LookupSwitchInstruction) {
                    foundTableSwitch = true;
                }
                if (el instanceof InvokeDynamicInstruction indy && indy.name().equalsString("makeConcatWithConstants")) {
                    foundConcatWithConstants = true;
                }
            }
        }
        assertTrue(foundLineNumberTable, "Generated .class must contain LineNumberTable");
        assertTrue(foundLocalVarTable, "Generated .class must contain LocalVariableTable");
        assertTrue(foundTableSwitch, "Generated .class must emit tableswitch/lookupswitch for when");
        assertTrue(foundConcatWithConstants, "Generated .class must use StringConcatFactory.makeConcatWithConstants");

        byte[] pointBytes = compiled.extraClasses().get("демо/блок1/Точка");
        assertTrue(pointBytes != null, "Точка class bytes must be generated");
        Path outDir = tmp.resolve("classes");
        compiler.write(compiled, outDir);
        try (var cl = new java.net.URLClassLoader(new java.net.URL[]{outDir.toUri().toURL()})) {
            JavaInterop interop = new JavaInterop(cl);
            var metaOpt = interop.readIrkutMetadata("демо.блок1.Точка");
            assertTrue(metaOpt.isPresent(), "@IrkutMetadata must be readable via ClassModel");
            assertTrue(metaOpt.get().schemaVersion() == 1, "schemaVersion must be 1");
            assertTrue(Compiler.VERSION.equals(metaOpt.get().compilerVersion()), "compilerVersion must be " + Compiler.VERSION);
            assertTrue(metaOpt.get().properties().contains("x:val:nonnull"), "properties metadata must contain x:val:nonnull");
            assertTrue(metaOpt.get().properties().contains("y:var:nonnull"), "properties metadata must contain y:var:nonnull");
        }
    }

    private static void testLocalVariableRangesAndMirScalarization() throws Exception {
        Path tmp = Files.createTempDirectory("irkut-block1-ranges-");
        Path src = tmp.resolve("RangesAndNullable.irk");
        String code = String.join("\n",
            "функция диапазоны(флаг: логическое): целое32 {",
            "    перем итог: целое32 = 1",
            "    если флаг {",
            "        перем веткаА: целое32 = 10",
            "        итог += веткаА",
            "    } иначе {",
            "        перем веткаБ: целое32 = 20",
            "        итог += веткаБ",
            "    }",
            "    вернуть итог",
            "}",
            "",
            "функция безУпаковки(n: целое32): целое32 {",
            "    перем х: целое32? = 100",
            "    перем пара: целое32? = пусто",
            "    если n > 0 {",
            "        пара = n",
            "    }",
            "    вернуть (х ?? 0) + (пара ?? 5)",
            "}",
            "",
            "вывести(диапазоны(истина))",
            "вывести(безУпаковки(7))"
        );
        Files.writeString(src, code, StandardCharsets.UTF_8);

        Compiler compiler = new Compiler();
        Compiler.Compiled compiled = compiler.compile(src, tmp, true);
        ClassModel model = java.lang.classfile.ClassFile.of().parse(compiled.classBytes());

        boolean checkedRanges = false;
        boolean checkedUnboxed = false;
        for (MethodModel mm : model.methods()) {
            if (mm.methodName().equalsString("диапазоны") && mm.code().isPresent()) {
                CodeModel cm = mm.code().get();
                LocalVariableInfo branchA = null;
                LocalVariableInfo branchB = null;
                for (Attribute<?> attr : cm.attributes()) {
                    if (attr instanceof LocalVariableTableAttribute lvt) {
                        for (LocalVariableInfo info : lvt.localVariables()) {
                            if (info.name().equalsString("веткаА")) branchA = info;
                            if (info.name().equalsString("веткаБ")) branchB = info;
                        }
                    }
                }
                assertTrue(branchA != null && branchB != null, "Both branch local variables must appear in LocalVariableTable");
                assertTrue(branchA.startPc() != branchB.startPc() || branchA.length() != branchB.length(),
                    "Branch-scoped locals must have distinct PC ranges rather than whole-method scope");
                checkedRanges = true;
            }
            if (mm.methodName().equalsString("безУпаковки") && mm.code().isPresent()) {
                boolean hasIntegerBoxing = false;
                for (CodeElement el : mm.code().get()) {
                    if (el instanceof InvokeInstruction inv
                            && inv.owner().asInternalName().equals("java/lang/Integer")
                            && inv.name().equalsString("valueOf")) {
                        hasIntegerBoxing = true;
                    }
                }
                assertTrue(!hasIntegerBoxing, "MIR scalar/pair optimization must eliminate Integer.valueOf boxing");
                checkedUnboxed = true;
            }
        }
        assertTrue(checkedRanges, "Method диапазоны must be verified");
        assertTrue(checkedUnboxed, "Method безУпаковки must be verified");
    }

    private static void testJavaEnumSwitchAndProfileValidation() throws Exception {
        Path tmp = Files.createTempDirectory("irkut-block1-enum-");
        Path src = tmp.resolve("JavaEnumSwitch.irk");
        String code = String.join("\n",
            "подключить java.time.DayOfWeek",
            "функция типДня(д: DayOfWeek): целое32 = выбор (д) {",
            "    DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> 1",
            "    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY -> 2",
            "}",
            "вывести(типДня(DayOfWeek.FRIDAY))"
        );
        Files.writeString(src, code, StandardCharsets.UTF_8);

        Compiler perfCompiler = new Compiler(
            Thread.currentThread().getContextClassLoader(),
            true,
            irkut.lexer.LanguagePack.russian(),
            Compiler.IrDumpMode.NONE,
            "performance",
            List.of("strict-metadata", "mir-scalar-nullable", "switch-opt", "condy-constants", "debug-scopes")
        );
        Compiler.Compiled compiled = perfCompiler.compile(src, tmp, true);
        assertTrue("performance".equals(compiled.buildMetadata().get("execution_profile")), "execution_profile metadata must match");

        ClassModel model = java.lang.classfile.ClassFile.of().parse(compiled.classBytes());
        boolean foundJavaEnumTableSwitch = false;
        for (MethodModel mm : model.methods()) {
            if (mm.methodName().equalsString("типДня") && mm.code().isPresent()) {
                for (CodeElement el : mm.code().get()) {
                    if (el instanceof TableSwitchInstruction) {
                        foundJavaEnumTableSwitch = true;
                    }
                }
            }
        }
        assertTrue(foundJavaEnumTableSwitch, "External Java enum when must emit tableswitch");

        boolean rejectedUnknownProfile = false;
        try {
            irkut.project.ProjectConfig.validateProfileAndFeatures("unknown-profile", List.of());
        } catch (IllegalArgumentException ex) {
            rejectedUnknownProfile = ex.getMessage().contains("ИРК-КОНФ-0001");
        }
        assertTrue(rejectedUnknownProfile, "Unknown profile must be rejected with ИРК-КОНФ-0001");

        boolean rejectedConflict = false;
        try {
            irkut.project.ProjectConfig.validateProfileAndFeatures("jvm", List.of("preview-llvm"));
        } catch (IllegalArgumentException ex) {
            rejectedConflict = ex.getMessage().contains("ИРК-КОНФ-0003");
        }
        assertTrue(rejectedConflict, "Conflicting profile/feature must be rejected with ИРК-КОНФ-0003");
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }
}
