#include <stdint.h>
int32_t read_flag(const void *p) {return *(const unsigned char *)p != 0;}
