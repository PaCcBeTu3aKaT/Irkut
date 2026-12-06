#include <stddef.h>
#include <stdbool.h>
#include <stdio.h>
typedef struct { float x,y; } Vec2;
typedef struct { float x,y,z; } Vec3;
typedef struct { float x,y,z,w; } Vec4;
typedef struct { Vec2 c0,c1; } Mat2;
typedef struct { Vec3 c0,c1,c2; } Mat3;
typedef struct { Vec4 c0,c1,c2,c3; } Mat4;
typedef struct {
    float prefix;
    Vec2 v2;
    Vec3 v3;
    float weight;
    Vec4 v4;
    Mat2 m2;
    Mat3 m3;
    Mat4 m4;
    Vec3 grid[2][2];
    Mat3 matrices[2];
    bool enabled;
} Record;
Vec3 vector_add(Vec3 a,Vec3 b){return (Vec3){a.x+b.x,a.y+b.y,a.z+b.z};}
Mat3 matrix_identity(Mat3 a){return a;}
#define OFFSET(field) printf("C-offset " #field " %zu\n",offsetof(Record,field))
#define SIZE(T,name) printf("C-size " #name " %zu\n",sizeof(T));printf("C-align " #name " %zu\n",_Alignof(T))
int main(void){
    OFFSET(prefix);OFFSET(v2);OFFSET(v3);OFFSET(weight);OFFSET(v4);OFFSET(m2);OFFSET(m3);OFFSET(m4);OFFSET(grid);OFFSET(matrices);OFFSET(enabled);
    SIZE(Record,Record);SIZE(Vec2,vec2);SIZE(Vec3,vec3);SIZE(Vec4,vec4);SIZE(Mat2,mat2);SIZE(Mat3,mat3);SIZE(Mat4,mat4);
    return 0;
}
