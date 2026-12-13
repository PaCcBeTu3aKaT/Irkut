#include <stdint.h>
#include <stddef.h>

#if defined(_WIN32)
#define EXPORT __declspec(dllexport)
#else
#define EXPORT __attribute__((visibility("default")))
#endif

#if defined(__linux__) && defined(__x86_64__) && defined(__clang__) && !defined(IRKUT_DISABLE_MULTIVERSION)
#define MULTI __attribute__((target_clones("avx512f","avx2","default")))
#else
#define MULTI EXPORT
#endif

EXPORT int32_t irkut_science_abi(void) { return 1; }

MULTI void irkut_scale(int32_t n, double alpha, const double *a, double *out) {
    for (int32_t i=0;i<n;i++) out[i]=alpha*a[i];
}

MULTI void irkut_add_scaled(int32_t n, double alpha, const double *a, const double *b, double *out) {
    for (int32_t i=0;i<n;i++) out[i]=a[i]+alpha*b[i];
}

MULTI void irkut_matmul(int32_t rows, int32_t inner, int32_t cols,
                         const double *restrict a, const double *restrict b, double *restrict out) {
    const size_t r=(size_t)rows, k=(size_t)inner, c=(size_t)cols;
    for (size_t i=0;i<r*c;i++) out[i]=0.0;
    for (size_t ii=0;ii<r;ii+=64) {
        size_t ie=ii+64<r?ii+64:r;
        for (size_t kk=0;kk<k;kk+=64) {
            size_t ke=kk+64<k?kk+64:k;
            for (size_t jj=0;jj<c;jj+=64) {
                size_t je=jj+64<c?jj+64:c;
                for (size_t i=ii;i<ie;i++) {
                    for (size_t t=kk;t<ke;t++) {
                        double aik=a[i*k+t];
                        for (size_t j=jj;j<je;j++) out[i*c+j]+=aik*b[t*c+j];
                    }
                }
            }
        }
    }
}

MULTI void irkut_laplacian(int32_t n, int32_t dims, const double *restrict a,
                            const int32_t *shape, const double *inv, double *restrict out) {
    for (int32_t i=0;i<n;i++) out[i]=0.0;
    size_t stride=1;
    for (int32_t d=0;d<dims;d++) {
        const size_t m=(size_t)shape[d], block=stride*m;
        if (m>1) {
            for (size_t outer=0;outer<(size_t)n;outer+=block) {
                for (size_t x=0;x<m;x++) {
                    size_t cur=outer+x*stride;
                    size_t next=outer+(x+1==m?0:x+1)*stride;
                    size_t prev=outer+(x==0?m-1:x-1)*stride;
                    for (size_t j=0;j<stride;j++) {
                        double v=a[cur+j];
                        out[cur+j]+=((a[next+j]-v)+(a[prev+j]-v))*inv[d];
                    }
                }
            }
        }
        stride=block;
    }
}
