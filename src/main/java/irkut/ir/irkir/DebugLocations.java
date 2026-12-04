package irkut.ir.irkir;

import java.util.*;

/**
 * Materializes source-level lexical bindings in JVM locals independently of
 * computational SSA slots. Availability is a forward must-analysis; scopes
 * are supplied by HIR lowering, not inferred from textual SSA names.
 */
final class DebugLocations {
    private final Map<Mir.DebugLocal, Integer> slots = new LinkedHashMap<>();
    private final Map<Integer, Set<Mir.DebugLocal>> entryAvailable = new HashMap<>();
    private final Set<Mir.DebugLocal> scope = new LinkedHashSet<>();
    private final Set<Mir.DebugLocal> available = new LinkedHashSet<>();
    private record Range(String label, int startIndex) {}
    private final Map<Mir.DebugLocal, Range> open = new LinkedHashMap<>();
    final int maxLocals;
    private int labelCounter;

    DebugLocations(Mir.Function fn, int firstSlot) {
        Set<Mir.DebugLocal> universe = new LinkedHashSet<>();
        for (Mir.Block b : fn.blocks) for (Mir.Instr instr : b.instructions)
            if (instr instanceof Mir.DebugBindInstr db && db.value()!=null) universe.add(db.local());
        // A debug value is live where its source binding is visible, even
        // after its last computational use. Propagate this liveness across
        // CFG edges before sharing storage between lexical bindings.
        Map<Mir.DebugLocal, Set<Mir.DebugLocal>> conflicts = new HashMap<>();
        for (Mir.DebugLocal v : universe) conflicts.put(v, new HashSet<>());
        Map<Integer, Set<Mir.DebugLocal>> live = new HashMap<>();
        Map<Integer, List<Set<Mir.DebugLocal>>> scopes = new HashMap<>();
        for (Mir.Block b : fn.blocks) {
            live.put(b.id, new LinkedHashSet<>());
            Set<Mir.DebugLocal> active = new LinkedHashSet<>(b.debugScopeAtEntry);
            List<Set<Mir.DebugLocal>> points = new ArrayList<>();
            points.add(new LinkedHashSet<>(active));
            for (Mir.Instr instr : b.instructions) {
                if (instr instanceof Mir.DebugScopeInstr ds) {
                    if (ds.enter()) active.add(ds.local()); else active.remove(ds.local());
                }
                points.add(new LinkedHashSet<>(active));
            }
            scopes.put(b.id, points);
        }
        boolean liveChanged;
        do {
            liveChanged=false;
            for (int i=fn.blocks.size()-1;i>=0;i--) {
                Mir.Block b=fn.blocks.get(i);
                Set<Mir.DebugLocal> now=new LinkedHashSet<>(), ex=new LinkedHashSet<>();
                if(b.terminator!=null)for(int succ:b.terminator.successorIds())now.addAll(live.get(succ));
                for(int succ:b.exceptionalSuccessors)ex.addAll(live.get(succ));
                var points=scopes.get(b.id);
                now.addAll(points.getLast());now.addAll(ex);now.retainAll(universe);
                interfere(now,conflicts);
                for(int j=b.instructions.size()-1;j>=0;j--){
                    Mir.Instr instr=b.instructions.get(j);
                    if(instr instanceof Mir.DebugBindInstr db){
                        if(db.value()!=null && universe.contains(db.local())){
                            var all=new LinkedHashSet<>(now);all.add(db.local());interfere(all,conflicts);
                        }
                        now.remove(db.local());
                    }
                    now.addAll(points.get(j));now.addAll(ex);now.retainAll(universe);interfere(now,conflicts);
                }
                if(!now.equals(live.get(b.id))){live.put(b.id,now);liveChanged=true;}
            }
        }while(liveChanged);
        int next=firstSlot;
        for(Mir.DebugLocal v:universe){
            int chosen=firstSlot;
            search: for(;chosen<next;chosen++){
                for(Mir.DebugLocal other:conflicts.get(v)){
                    Integer at=slots.get(other);
                    if(at!=null && chosen<at+other.type().slots() && at<chosen+v.type().slots())continue search;
                }
                break;
            }
            slots.put(v,chosen);next=Math.max(next,chosen+v.type().slots());
        }
        maxLocals = next;
        if (universe.isEmpty()) return;

        Map<Integer, Set<Mir.DebugLocal>> normal = new HashMap<>(), exceptional = new HashMap<>();
        for (Mir.Block b : fn.blocks) {
            entryAvailable.put(b.id, b.id==fn.entryBlockId ? new LinkedHashSet<>() : new LinkedHashSet<>(universe));
            normal.put(b.id, new LinkedHashSet<>(universe));
            exceptional.put(b.id, new LinkedHashSet<>(universe));
        }
        boolean changed;
        do {
            changed=false;
            for (Mir.Block b : fn.blocks) {
                if (!reachable(fn,b.id)) continue;
                Set<Mir.DebugLocal> in = new LinkedHashSet<>(universe);
                if (b.id==fn.entryBlockId) in.clear();
                else {
                    boolean hasPred=false;
                    for (int pred : b.predecessors) if (reachable(fn,pred)) {
                        hasPred=true;
                        Mir.Block p = fn.blocks.get(pred);
                        if (p.terminator!=null && p.terminator.successorIds().contains(b.id)) in.retainAll(normal.get(pred));
                        if (p.exceptionalSuccessors.contains(b.id)) in.retainAll(exceptional.get(pred));
                    }
                    if (!hasPred) in.clear();
                }
                Set<Mir.DebugLocal> out = new LinkedHashSet<>(in), ex = new LinkedHashSet<>(in);
                for (Mir.Instr instr : b.instructions) {
                    if (instr instanceof Mir.DebugBindInstr db) {
                        if (db.value()!=null && slots.containsKey(db.local())) { invalidateOverlaps(out,db.local()); out.add(db.local()); }
                        else out.remove(db.local());
                    }
                    // A handler may be entered before any instruction in its
                    // protected region; report only definitely initialized slots.
                    ex.retainAll(out);
                }
                if (!in.equals(entryAvailable.get(b.id)) || !out.equals(normal.get(b.id)) || !ex.equals(exceptional.get(b.id))) changed=true;
                entryAvailable.put(b.id,in); normal.put(b.id,out); exceptional.put(b.id,ex);
            }
        } while(changed);
    }
    private void invalidateOverlaps(Set<Mir.DebugLocal> set, Mir.DebugLocal local) {
        int start=slots.get(local),end=start+local.type().slots();
        set.removeIf(v -> !v.equals(local) && slots.containsKey(v) && slots.get(v)<end && start<slots.get(v)+v.type().slots());
    }
    private static boolean reachable(Mir.Function fn, int block) { return fn.dominatorTree==null || fn.dominatorTree.isReachable(block); }
    private static void interfere(Set<Mir.DebugLocal> set, Map<Mir.DebugLocal, Set<Mir.DebugLocal>> graph) {
        for (Mir.DebugLocal a : set) if (graph.containsKey(a)) for (Mir.DebugLocal b : set)
            if (!a.equals(b) && graph.containsKey(b)) graph.get(a).add(b);
    }
    void start(Mir.Block block, String label, List<JvmLir.LirInstr> out, List<JvmLir.LocalVarScope> ranges) {
        scope.clear(); scope.addAll(block.debugScopeAtEntry);
        available.clear(); available.addAll(entryAvailable.getOrDefault(block.id,Set.of()));
        open.clear(); update(label,out,ranges);
    }
    void bind(Mir.DebugBindInstr bind, Map<Integer,Integer> values, List<JvmLir.LirInstr> out, List<JvmLir.LocalVarScope> ranges) {
        Integer dst=slots.get(bind.local());
        if (dst==null) return;
        if (bind.value()==null) available.remove(bind.local());
        else {
            out.add(new JvmLir.MoveSlot(bind.line(),dst,Objects.requireNonNull(values.get(bind.value().id())),bind.local().type()));
            invalidateOverlaps(available,bind.local());
            available.add(bind.local());
        }
        update(null,out,ranges);
    }
    void scope(Mir.DebugScopeInstr change,List<JvmLir.LirInstr> out,List<JvmLir.LocalVarScope> ranges) {
        if(change.enter())scope.add(change.local());else scope.remove(change.local());
        update(null,out,ranges);
    }
    void finish(List<JvmLir.LirInstr> out,List<JvmLir.LocalVarScope> ranges) {
        scope.clear(); update(null,out,ranges);
    }
    private void update(String existing,List<JvmLir.LirInstr> out,List<JvmLir.LocalVarScope> ranges) {
        Map<String,Mir.DebugLocal> visible=new LinkedHashMap<>();
        // Shadowing hides an outer variable even when the inner one has been
        // optimized out. Do not accidentally show the outer value instead.
        for(Mir.DebugLocal v:scope) visible.merge(v.name(),v,(a,b)->a.id()>b.id()?a:b);
        Set<Mir.DebugLocal> wanted=new LinkedHashSet<>(visible.values());wanted.retainAll(available);wanted.retainAll(slots.keySet());
        if(open.keySet().equals(wanted))return;
        String label=existing!=null?existing:"debug_scope_"+labelCounter++;
        if(existing==null)out.add(new JvmLir.LabelMark(0,label));
        int at=out.size()-1;
        for(Mir.DebugLocal v:new ArrayList<>(open.keySet()))if(!wanted.contains(v)){
            Range r=open.remove(v);
            boolean hasCode=false;
            for(int i=r.startIndex()+1;i<at;i++)if(!(out.get(i) instanceof JvmLir.LabelMark) && !(out.get(i) instanceof JvmLir.LineMark)){hasCode=true;break;}
            if(hasCode)ranges.add(new JvmLir.LocalVarScope(v.name(),v.type().descriptor(),slots.get(v),r.label(),label));
        }
        for(Mir.DebugLocal v:wanted)if(!open.containsKey(v))open.put(v,new Range(label,at));
    }
}
