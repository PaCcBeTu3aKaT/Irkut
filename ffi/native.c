#include <stdint.h>
#include <stdbool.h>
#include <stddef.h>

int8_t i8(int8_t x) { return x; }
int16_t i16(int16_t x) { return x; }
uint16_t u16(uint16_t x) { return x; }
int64_t i64(int64_t x) { return x; }
float f32(float x) { return x; }
double f64(double x) { return x; }
bool boolean_not(bool x) { return !x; }
int32_t sum(const int32_t *p, int32_t n) { int32_t v=0; for(int32_t i=0;i<n;i++)v+=p[i]; return v; }
void store(int32_t *p,int32_t x) { p[0]=x; }
int32_t callback(int32_t (*fn)(int32_t),int32_t x) { return fn(x); }
int32_t callback2(int32_t (*fn)(int32_t,int32_t),int32_t x,int32_t y) { return fn(x,y); }
int64_t callback64(int64_t (*fn)(int64_t),int64_t x) { return fn(x); }
double callback_double(double (*fn)(double),double x) { return fn(x); }
void callback_void(void (*fn)(void)) { fn(); }
struct Point { int32_t x; int32_t y; };
struct Particle { int64_t id; struct Point point; float mass; };
int32_t point_sum(const struct Particle *p) { return p[0].point.x+p[0].point.y; }
void point_set(struct Particle *p, int32_t x) { p[0].point.x=x; }
