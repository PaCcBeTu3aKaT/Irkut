package иркут.игры.трёхмерные;

import иркут.математика.Вектор3;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Индексированная полигональная треугольная сетка с нормалями, примитивами и загрузкой Wavefront OBJ.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.трёхмерные")
public final class Сетка3D {
    private final float[] positions;
    private final float[] normals;
    private final int[] indices;
    private final float[] uv;
    private final ОграничивающийЯщик bounds;

    public Сетка3D(float[] вершины, float[] нормали, int[] индексы) {
        this(вершины, нормали, индексы, new float[0]);
    }

    public Сетка3D(float[] вершины, float[] нормали, int[] индексы, float[] текстурные_координаты) {
        Objects.requireNonNull(вершины, "вершины");
        Objects.requireNonNull(нормали, "нормали");
        Objects.requireNonNull(индексы, "индексы");
        if (вершины.length == 0 || вершины.length % 3 != 0) {
            throw new IllegalArgumentException("Число координат вершин должно быть кратно 3 и > 0");
        }
        if (нормали.length != вершины.length) {
            throw new IllegalArgumentException("Длина массива нормалей должна совпадать с длиной вершин");
        }
        if (индексы.length == 0 || индексы.length % 3 != 0) {
            throw new IllegalArgumentException("Число индексов должно быть кратно 3 и > 0");
        }
        int vertCount = вершины.length / 3;
        Objects.requireNonNull(текстурные_координаты, "текстурные координаты");
        if (текстурные_координаты.length != 0 && текстурные_координаты.length != vertCount*2)
            throw new IllegalArgumentException("Нужны две UV-координаты на вершину");
        for (float v : вершины) if (!Float.isFinite(v)) throw new IllegalArgumentException("Неконечная вершина");
        for (float v : нормали) if (!Float.isFinite(v)) throw new IllegalArgumentException("Неконечная нормаль");
        for (float v : текстурные_координаты) if (!Float.isFinite(v)) throw new IllegalArgumentException("Неконечная UV-координата");
        for (int idx : индексы) {
            if (idx < 0 || idx >= vertCount) {
                throw new IndexOutOfBoundsException("Индекс вершины вне диапазона: " + idx);
            }
        }
        this.positions = вершины.clone();
        this.normals = нормали.clone();
        this.indices = индексы.clone();
        this.uv = текстурные_координаты.clone();
        this.bounds = computeBounds(this.positions);
    }

    private static ОграничивающийЯщик computeBounds(float[] pos) {
        float minX = pos[0], minY = pos[1], minZ = pos[2];
        float maxX = minX, maxY = minY, maxZ = minZ;
        for (int i = 3; i < pos.length; i += 3) {
            float x = pos[i], y = pos[i + 1], z = pos[i + 2];
            if (x < minX) minX = x; if (x > maxX) maxX = x;
            if (y < minY) minY = y; if (y > maxY) maxY = y;
            if (z < minZ) minZ = z; if (z > maxZ) maxZ = z;
        }
        return new ОграничивающийЯщик(new Вектор3(minX, minY, minZ), new Вектор3(maxX, maxY, maxZ));
    }

    public int вершин() { return positions.length / 3; }
    public int треугольников() { return indices.length / 3; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public float[] вершины() { return positions.clone(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public float[] нормали() { return normals.clone(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public int[] индексы() { return indices.clone(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ОграничивающийЯщик границы() { return bounds; }

    public boolean есть_текстурные_координаты() { return uv.length != 0; }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public float[] текстурные_координаты() { return uv.clone(); }
    float[] rawUV() { return uv; }
    float[] rawPositions() { return positions; }
    float[] rawNormals() { return normals; }
    int[] rawIndices() { return indices; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Сетка3D куб(double размер) {
        if (!Double.isFinite(размер) || размер <= 0) {
            throw new IllegalArgumentException("Размер куба > 0");
        }
        float h = (float) (размер * 0.5);
        float[] v = {
                -h,-h, h,  h,-h, h,  h, h, h, -h, h, h, // +Z
                 h,-h,-h, -h,-h,-h, -h, h,-h,  h, h,-h, // -Z
                 h,-h, h,  h,-h,-h,  h, h,-h,  h, h, h, // +X
                -h,-h,-h, -h,-h, h, -h, h, h, -h, h,-h, // -X
                -h, h, h,  h, h, h,  h, h,-h, -h, h,-h, // +Y
                -h,-h,-h,  h,-h,-h,  h,-h, h, -h,-h, h  // -Y
        };
        float[] n = {
                 0,0,1,  0,0,1,  0,0,1,  0,0,1,
                 0,0,-1, 0,0,-1, 0,0,-1, 0,0,-1,
                 1,0,0,  1,0,0,  1,0,0,  1,0,0,
                -1,0,0, -1,0,0, -1,0,0, -1,0,0,
                 0,1,0,  0,1,0,  0,1,0,  0,1,0,
                 0,-1,0, 0,-1,0, 0,-1,0, 0,-1,0
        };
        int[] idx = new int[36];
        for (int f = 0; f < 6; f++) {
            int base = f * 4;
            int out = f * 6;
            idx[out] = base; idx[out + 1] = base + 1; idx[out + 2] = base + 2;
            idx[out + 3] = base; idx[out + 4] = base + 2; idx[out + 5] = base + 3;
        }
        float[] uv = new float[48];
        for (int face=0; face<6; face++) System.arraycopy(new float[]{0,0,1,0,1,1,0,1},0,uv,face*8,8);
        return new Сетка3D(v, n, idx, uv);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Сетка3D плоскость(double ширина, double глубина) {
        if (!Double.isFinite(ширина) || !Double.isFinite(глубина) || ширина <= 0 || глубина <= 0) {
            throw new IllegalArgumentException("Размеры плоскости > 0");
        }
        float hw = (float) (ширина * 0.5);
        float hd = (float) (глубина * 0.5);
        float[] v = { -hw, 0, hd, hw, 0, hd, hw, 0, -hd, -hw, 0, -hd };
        float[] n = { 0, 1, 0, 0, 1, 0, 0, 1, 0, 0, 1, 0 };
        int[] idx = { 0, 1, 2, 0, 2, 3 };
        return new Сетка3D(v, n, idx, new float[]{0,0,1,0,1,1,0,1});
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Сетка3D сфера(double радиус, int кольца, int сектора) {
        if (!Double.isFinite(радиус) || радиус <= 0 || кольца < 3 || сектора < 3) {
            throw new IllegalArgumentException("Некорректные параметры сферы");
        }
        int vertCount = (кольца + 1) * (сектора + 1);
        float[] v = new float[vertCount * 3];
        float[] n = new float[vertCount * 3];
        int vi = 0;
        for (int r = 0; r <= кольца; r++) {
            double phi = Math.PI * r / кольца;
            double sinPhi = Math.sin(phi);
            double cosPhi = Math.cos(phi);
            for (int s = 0; s <= сектора; s++) {
                double theta = 2.0 * Math.PI * s / сектора;
                float nx = (float) (sinPhi * Math.cos(theta));
                float ny = (float) cosPhi;
                float nz = (float) (sinPhi * Math.sin(theta));
                n[vi] = nx; n[vi + 1] = ny; n[vi + 2] = nz;
                v[vi] = (float) (радиус * nx);
                v[vi + 1] = (float) (радиус * ny);
                v[vi + 2] = (float) (радиус * nz);
                vi += 3;
            }
        }
        int[] idx = new int[кольца * сектора * 6];
        int ii = 0;
        int row = сектора + 1;
        for (int r = 0; r < кольца; r++) {
            for (int s = 0; s < сектора; s++) {
                int a = r * row + s;
                int b = (r + 1) * row + s;
                idx[ii++] = a; idx[ii++] = b; idx[ii++] = b + 1;
                idx[ii++] = a; idx[ii++] = b + 1; idx[ii++] = a + 1;
            }
        }
        float[] uv=new float[vertCount*2];
        for(int r=0;r<=кольца;r++)for(int k=0;k<=сектора;k++){
            int i=(r*(сектора+1)+k)*2;uv[i]=(float)k/сектора;uv[i+1]=1f-(float)r/кольца;
        }
        return new Сетка3D(v, n, idx, uv);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Сетка3D из_obj(String obj_текст) {
        Objects.requireNonNull(obj_текст, "obj_текст");
        List<Float> rawPos = new ArrayList<>();
        List<Float> rawUV = new ArrayList<>(), rawNorm = new ArrayList<>(), outUV = new ArrayList<>();
        boolean hasUV = false;
        List<Float> outPos = new ArrayList<>();
        List<Float> outNorm = new ArrayList<>();
        List<Integer> outIdx = new ArrayList<>();

        for (String rawLine : obj_текст.split("\n")) {
            String line = rawLine.split("#",2)[0].trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] tokens = line.split("\\s+");
            if (tokens[0].equals("v") && tokens.length >= 4) {
                rawPos.add(Float.parseFloat(tokens[1]));
                rawPos.add(Float.parseFloat(tokens[2]));
                rawPos.add(Float.parseFloat(tokens[3]));
            } else if (tokens[0].equals("vt") && tokens.length >= 3) {
                rawUV.add(Float.parseFloat(tokens[1]));rawUV.add(Float.parseFloat(tokens[2]));
            } else if (tokens[0].equals("vn") && tokens.length >= 4) {
                rawNorm.add(Float.parseFloat(tokens[1]));rawNorm.add(Float.parseFloat(tokens[2]));rawNorm.add(Float.parseFloat(tokens[3]));
            } else if (tokens[0].equals("f") && tokens.length >= 4) {
                int[][] face = new int[tokens.length - 1][3];
                for(int i=1;i<tokens.length;i++){
                    String[] part=tokens[i].split("/",-1);
                    if(part.length>3)throw new IllegalArgumentException("Некорректная вершина OBJ");
                    face[i-1][0]=objIndex(part[0],rawPos.size()/3);
                    face[i-1][1]=part.length>1&&!part[1].isEmpty()?objIndex(part[1],rawUV.size()/2):-1;
                    face[i-1][2]=part.length>2&&!part[2].isEmpty()?objIndex(part[2],rawNorm.size()/3):-1;
                    if(face[i-1][1]>=0)hasUV=true;
                }
                for(int i=1;i+1<face.length;i++)
                    appendTriangle(rawPos,rawUV,rawNorm,face[0],face[i],face[i+1],outPos,outNorm,outUV,outIdx);
            }
        }

        if (outIdx.isEmpty()) {
            throw new IllegalArgumentException("В OBJ отсутствуют треугольные грани");
        }
        float[] v = new float[outPos.size()];
        float[] n = new float[outNorm.size()];
        int[] idx = new int[outIdx.size()];
        for (int i = 0; i < v.length; i++) v[i] = outPos.get(i);
        for (int i = 0; i < n.length; i++) n[i] = outNorm.get(i);
        for (int i = 0; i < idx.length; i++) idx[i] = outIdx.get(i);
        float[] uv=hasUV?new float[outUV.size()]:new float[0];
        for(int i=0;i<uv.length;i++)uv[i]=outUV.get(i);
        return new Сетка3D(v,n,idx,uv);
    }

    private static int objIndex(String raw, int count) {
        int i=Integer.parseInt(raw);int result=i>0?i-1:count+i;
        if(i==0||result<0||result>=count)throw new IllegalArgumentException("Индекс OBJ вне диапазона: "+raw);
        return result;
    }

    private static void appendTriangle(
            List<Float> rawPos, List<Float> rawUV, List<Float> rawNorm, int[] va, int[] vb, int[] vc,
            List<Float> outPos, List<Float> outNorm, List<Float> outUV, List<Integer> outIdx) {
        int a=va[0],b=vb[0],c=vc[0];
        float ax = rawPos.get(a * 3), ay = rawPos.get(a * 3 + 1), az = rawPos.get(a * 3 + 2);
        float bx = rawPos.get(b * 3), by = rawPos.get(b * 3 + 1), bz = rawPos.get(b * 3 + 2);
        float cx = rawPos.get(c * 3), cy = rawPos.get(c * 3 + 1), cz = rawPos.get(c * 3 + 2);
        Вектор3 ab = new Вектор3(bx - ax, by - ay, bz - az);
        Вектор3 ac = new Вектор3(cx - ax, cy - ay, cz - az);
        Вектор3 n = ab.векторное(ac).нормализовать();
        if (n.длина() == 0f) n = new Вектор3(0f, 1f, 0f);
        int base = outPos.size() / 3;
        outPos.add(ax); outPos.add(ay); outPos.add(az);
        outPos.add(bx); outPos.add(by); outPos.add(bz);
        outPos.add(cx); outPos.add(cy); outPos.add(cz);
        int[][] refs={va,vb,vc};
        for (int k = 0; k < 3; k++) {
            int[] ref=refs[k];int ni=ref[2],ti=ref[1];
            if(ni<0){outNorm.add(n.getX());outNorm.add(n.getY());outNorm.add(n.getZ());}
            else for(int j=0;j<3;j++)outNorm.add(rawNorm.get(3*ni+j));
            outUV.add(ti<0?0f:rawUV.get(2*ti));outUV.add(ti<0?0f:rawUV.get(2*ti+1));
            outIdx.add(base + k);
        }
    }
}
