package иркут.математика;
import java.util.*;
public final class Граф {
    private final int n;
    private final List<List<Edge>> edges;
    private record Edge(int to,double weight){}
    private record Entry(int node,double distance){}
    public Граф(int вершины){if(вершины<1)throw new IllegalArgumentException();n=вершины;edges=new ArrayList<>(n);for(int i=0;i<n;i++)edges.add(new ArrayList<>());}
    public void ребро(int a,int b,double вес){Objects.checkIndex(a,n);Objects.checkIndex(b,n);if(!(вес>=0&&Double.isFinite(вес)))throw new IllegalArgumentException("Дейкстра требует неотрицательные конечные веса");edges.get(a).add(new Edge(b,вес));}
    public double[] расстояния(int начало){Objects.checkIndex(начало,n);double[] d=new double[n];Arrays.fill(d,Double.POSITIVE_INFINITY);d[начало]=0;PriorityQueue<Entry> q=new PriorityQueue<>(Comparator.comparingDouble(Entry::distance));q.add(new Entry(начало,0));while(!q.isEmpty()){Entry u=q.remove();if(u.distance!=d[u.node])continue;for(Edge e:edges.get(u.node)){double v=u.distance+e.weight;if(v<d[e.to]){d[e.to]=v;q.add(new Entry(e.to,v));}}}return d;}

    public void edge(int a, int b, double вес){ребро(a,b,вес);}
    public double[] distances(int начало){return расстояния(начало);}
}
