import random,sys
from PIL import Image
random.seed(7)
im=Image.new('RGBA',(64,64),(0,0,0,0));P=im.putpixel
def c(h): return tuple(int(h[i:i+2],16) for i in (0,2,4))
def sh(col,k): return tuple(max(0,min(255,int(v*k))) for v in col)+(255,)
def fill(x,y,w,h,f):
    for j in range(h):
        for i in range(w):
            v=f(i,j)
            if v is not None: P((x+i,y+j),v)
def noise(col,a=.07,grad=.12,h=12):
    col=c(col); return lambda i,j: sh(col,1+grad*(.5-j/h)+random.uniform(-a,a))
def box(x,y,w,h,d,side,top=None,bot=None):
    top=top or side;bot=bot or side
    fill(x+d,y,w,d,top);fill(x+d+w,y,w,d,bot)
    for a,b in ((x,d),(x+d,w),(x+d+w,d),(x+2*d+w,w)): fill(a,y+d,b,h,side)
SK='e8b48f';HA='6e4a33';HO='2a2440';HD='1f1a31';VI='8a62f8';CY='4fd6f2';PA='1b1d28';SH='eceaf6'
# head
box(0,0,8,8,8,noise(SK,.02,.1,8),noise(HA,.12,0),noise(SK,.02,0))
hair=noise(HA,.13,.25,8)
for x,w,cut in ((0,8,[4,5,4,5,5,6,5,5]),(16,8,[5,5,6,5,4,5,4,4]),(24,8,[7,7,8,8,8,8,7,7]),(8,8,[3,2,2,1,2,2,3,3])):
    for i in range(w):
        for j in range(cut[i]): P((x+i,8+j),hair(i,j))
F=lambda i,j,h,k=1: P((8+i,8+j),sh(c(h),k))
F(1,4,'ffffff');F(2,4,'5b3ad6');F(5,4,'5b3ad6');F(6,4,'ffffff')
F(1,3,HA);F(2,3,HA);F(5,3,HA);F(6,3,HA)
F(3,5,SK,.9);F(4,5,SK,.9);F(3,6,'b5705c');F(4,6,'b5705c');F(5,6,'c98a70')
# hat layer: headphones
for x0 in (0,16):
    for j in range(2,7):
        for i in range(2,6):
            e=i in(2,5) or j in(2,6)
            if e and (i in(2,5) and j in(2,6)): continue
            P((32+x0+i,8+j),sh(c('2b2b38' if e else VI),1.1 if j<4 else .95))
    P((32+x0+3,8+4),sh(c(CY),1));P((32+x0+4,8+4),sh(c(CY),1))
    for j in range(0,2): 
        for i in (3,4): P((32+x0+i,8+j),sh(c('2b2b38'),1.15))
for i in range(8):
    for j in (3,4): P((40+i,j),sh(c('34343f'),1.15 if j==3 else .95))
# body
box(16,16,8,12,4,noise(HO),noise(HO,.05,0),noise(PA,.05,0))
B=lambda i,j,h,k=1: P((20+i,20+j),sh(c(h),k))
for j in range(0,2): B(3,j,SK,.9);B(4,j,SK,.9)
for j in range(12): 
    if j>1: B(3,j,'14111f');
for i in range(8): B(i,11,HD);P((32+i,31),sh(c(HD),1))
B(2,2,'d9d4ee');B(5,2,'d9d4ee');B(2,3,'d9d4ee');B(5,3,'d9d4ee');B(2,4,CY);B(5,4,CY)
for i,j in ((1,8),(2,8),(5,8),(6,8),(1,9),(6,9)): B(i,j,HD)
# back: K-like chevrons in brand colours
K=lambda i,j,h,k=1: P((32+i,20+j),sh(c(h),k))
for j in range(3,9): K(1,j,'ffffff');
for i,j in ((4,3),(3,4),(2,5),(2,6),(3,7),(4,8)): K(i,j,VI)
for i,j in ((6,3),(5,4),(4,5),(4,6),(5,7),(6,8)): K(i,j,CY)
for i in range(8): 
    for j in range(2): K(i,j,HD,1.15)
# arms (wide)
def arm(x,y):
    s=noise(HO)
    def side(i,j):
        if j>=10: return sh(c(SK),1+random.uniform(-.02,.02))
        if j==9: return sh(c(HD),1)
        if j==4: return sh(c(VI),1)
        if j==5: return sh(c(CY),.95)
        return s(i,j)
    box(x,y,4,12,4,side,noise(HO,.05,0),noise(SK,.02,0))
arm(40,16);arm(32,48)
def leg(x,y):
    s=noise(PA,.09)
    def side(i,j):
        if j==11: return sh(c('b9b5cc'),1)
        if j>=9: return sh(c(SH),1.0+random.uniform(-.03,.02)) if not(j==10 and i==1) else sh(c(VI),1)
        return s(i,j)
    box(x,y,4,12,4,side,noise(PA,.05,0),noise('b9b5cc',.03,0))
leg(0,16);leg(16,48)
im.save(sys.argv[1])
