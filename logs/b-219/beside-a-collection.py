"""collections a visit, and how many idle gaps lie within 60 ms after or before one's pause"""
import sys
for f in sys.argv[1:]:
    G={};F=[]
    for l in open(f):
        l=l.rstrip('\n').split(',')
        if l[0]=='g' and l[1]!='id': G[int(l[1])]=l[2]
        if l[0]=='f' and l[3].isdigit(): F.append((l[1],int(l[3]),int(l[5]),int(l[6])))
    n=len(G)/49; T=8.333e6
    gc=[b[1] for a,b in zip(F,F[1:]) if b[3]>a[3]]; total=(F[-1][3]-F[0][3])/1e6
    idle=[a[1] for a,b in zip(F,F[1:]) if a[0]==b[0] and a[0].isdigit() and G[int(a[0])] not in('Late','Blank') and b[1]-a[1]>1.5*T and a[2]-a[1]<=T and b[3]-a[3]<=1e6]
    import bisect
    near=0
    for t in idle:
        i=bisect.bisect(gc,t-60e6); near+= i<len(gc) and gc[i]<t+60e6
    print(f"{f.split('/')[-1]:32} collections a visit {len(gc)/n:5.0f}, pauses {total/n:6.1f} ms a visit; idle gaps {len(idle)/n:4.0f}, of them near a collection {near/max(1,len(idle)):.0%}")
