#include <stdint.h>
struct Point { int32_t x,y; };
struct Particle { int64_t id; struct Point point; float mass; };
struct Point shift(struct Point p,int32_t d){p.x+=d;p.y+=d;return p;}
int64_t particle(struct Particle p){return p.id+p.point.x+p.point.y+(int64_t)p.mass;}
static int32_t value=42;
const int32_t* pointer(void){return &value;}
int32_t read_pointer(const int32_t *p){return *p;}
struct Particle shift_particle(struct Particle p, int32_t d){p.id+=d;p.point.x+=d;p.point.y+=d;return p;}
int32_t *next_ptr(int32_t *p){return p+1;}
int32_t *wrong_ptr(int32_t *p){(void)p;return &value;}
int32_t *null_ptr(int32_t *p){(void)p;return 0;}
