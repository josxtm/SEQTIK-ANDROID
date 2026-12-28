#define _GNU_SOURCE
#include <errno.h>
int link(const char *oldpath,const char *newpath){(void)oldpath;(void)newpath;errno=EPERM;return -1;}
int linkat(int oldfd,const char *oldpath,int newfd,const char *newpath,int flags){(void)oldfd;(void)oldpath;(void)newfd;(void)newpath;(void)flags;errno=EPERM;return -1;}
