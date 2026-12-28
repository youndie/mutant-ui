"""collections a visit, and how many intervals over 1.5 T with an idle thread lie within 60 ms of one; T is the median interval of the blank page"""
import bisect, statistics, sys
for f in sys.argv[1:]:
    G={};F=[]
    for l in open(f):
        l=l.rstrip('\n').split(',')
        if l[0]=='g' and l[1]!='id': G[l[1]]=l[2]
        if l[0]=='f' and l[3].isdigit(): F.append((l[1],int(l[3]),int(l[5]),int(l[6])))
    n=len(G)/49; P=list(zip(F,F[1:]))
    T=statistics.median(b[1]-a[1] for a,b in P if G.get(a[0])=='Blank'==G.get(b[0]))
    gc=[b[1] for a,b in P if b[3]>a[3]]; total=(F[-1][3]-F[0][3])/1e6
    long=[(a,b) for a,b in P if a[0]==b[0] and G.get(a[0],'Late') not in('Late','Blank') and b[1]-a[1]>1.5*T]
    idle=[a[1] for a,b in long if a[2]-a[1]<=T and b[3]-a[3]<=1e6]
    def near(t):
        i=bisect.bisect(gc,t-60e6); return i<len(gc) and gc[i]<t+60e6
    span=F[-1][1]-F[0][1]; chance=min(1,sum(min(120e6,y-x) for x,y in zip(gc,gc[1:]))/span)
    print(f"{f.split('/')[-1]}: T {T/1e6:.2f} ms, collections a visit {len(gc)/n:.0f}, pauses {total/n:.0f} ms a visit; long intervals a visit {len(long)/n:.0f}, idle {len(idle)/n:.0f}, of them beside a collection {sum(map(near,idle))/max(1,len(idle)):.0%} (by chance {chance:.0%})")
