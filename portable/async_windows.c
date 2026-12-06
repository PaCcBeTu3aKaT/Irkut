#include <windows.h>
#include <stdint.h>
#include <stdlib.h>

static HANDLE threads[2];
static HANDLE ready;
static int created;
static int32_t (*handler)(int32_t);
static int32_t outputs[2];
static DWORD WINAPI worker(LPVOID data) {
    int i=(int)(intptr_t)data;
    if(WaitForSingleObject(ready,INFINITE)!=WAIT_OBJECT_0)abort();
    outputs[i]=handler(20+i);
    return 0;
}
void start(int32_t (*fn)(int32_t)) {
    if(created)abort();
    handler=fn;
    ready=CreateEventW(NULL,TRUE,FALSE,NULL);
    if(!ready)abort();
    for(int i=0;i<2;i++) {
        threads[i]=CreateThread(NULL,0,worker,(LPVOID)(intptr_t)i,0,NULL);
        if(!threads[i])abort();
        created++;
    }
}
void release_workers(void) { if(!SetEvent(ready))abort(); }
void stop(void) {
    release_workers();
    if(WaitForMultipleObjects((DWORD)created,threads,TRUE,INFINITE)!=WAIT_OBJECT_0)abort();
    for(int i=0;i<created;i++)if(!CloseHandle(threads[i]))abort();
    if(!CloseHandle(ready))abort();
    created=0;
    handler=NULL;
    ready=NULL;
}
int32_t result(int32_t i) { return outputs[i]; }
