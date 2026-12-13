package irkut.ir.irkir;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

final class TypeHierarchy {
    private TypeHierarchy() {}
    record Entry(String type,boolean closed,List<String> concrete,List<String> allocated) {}
    static List<Entry> analyze(Hir.Module hir,Map<Mir.Function,Map<Integer,Hir.ClassDecl>> exact) {
        var byInternal=new HashMap<String,Hir.ClassDecl>();for(var cls:hir.classes())byInternal.put(cls.internalName(),cls);
        var descendants=new HashMap<String,Set<String>>();var allocated=new HashSet<String>();
        for(var values:exact.values())for(var cls:values.values())allocated.add(cls.internalName());
        for(var cls:hir.classes()) {
            if(cls.isAbstract()||cls.isInterface())continue;
            var work=new ArrayDeque<String>();var visited=new HashSet<String>();work.add(cls.internalName());
            while(!work.isEmpty()) {
                String type=work.removeFirst();if(!visited.add(type))continue;
                var declaration=byInternal.get(type);if(declaration==null)continue;
                descendants.computeIfAbsent(type,k->new TreeSet<>()).add(cls.internalName());
                work.add(declaration.superInternalName());work.addAll(declaration.interfaceInternalNames());
            }
        }
        var result=new ArrayList<Entry>();
        for(var cls:hir.classes()) {
            var concrete=List.copyOf(descendants.getOrDefault(cls.internalName(),Set.of()));
            result.add(new Entry(cls.internalName(),cls.isFinal()&&!cls.isInterface(),concrete,concrete.stream().filter(allocated::contains).toList()));
        }
        return List.copyOf(result);
    }
}
