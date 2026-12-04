package cn.study.machine;

import java.util.Arrays;

/** Detect a light sheet against a darker surround in a downsampled image. */
public final class PageOutline {
    private PageOutline() {}
    public static float[] find(int[] rgb, int width, int height) {
        if (width < 16 || height < 16 || width > 320 || height > 320 || rgb.length != width * height) return null;
        int[] light = new int[rgb.length];
        int[] rim = new int[2 * width + 2 * (height - 2)];
        int count = 0;
        for (int y=0; y<height; y++) for (int x=0; x<width; x++) {
            int i=y*width+x, c=rgb[i];
            light[i]=(((c>>>16)&255)*77+((c>>>8)&255)*150+(c&255)*29)>>>8;
            if (x==0 || y==0 || x==width-1 || y==height-1) rim[count++]=light[i];
        }
        Arrays.sort(rim);
        int cutoff=Math.max(110,rim[rim.length*3/4]+32);
        boolean[] seen=new boolean[rgb.length];
        int[] queue=new int[rgb.length];
        int best=rgb.length/6;
        float[] result=null;
        for (int seed=0; seed<rgb.length; seed++) {
            if (seen[seed] || light[seed]<cutoff) continue;
            int tail=1;
            queue[0]=seed;
            seen[seed]=true;
            int[] corners={seed,seed,seed,seed};
            boolean clipped=false;
            for(int head=0;head<tail;head++){
                int i=queue[head], x=i%width, y=i/width;
                if(x==0||y==0||x==width-1||y==height-1)clipped=true;
                for(int k=0;k<4;k++) if(score(i,k,width)>score(corners[k],k,width))corners[k]=i;
                if(x>0)tail=visit(i-1,tail,queue,seen,light,cutoff);
                if(x+1<width)tail=visit(i+1,tail,queue,seen,light,cutoff);
                if(y>0)tail=visit(i-width,tail,queue,seen,light,cutoff);
                if(y+1<height)tail=visit(i+width,tail,queue,seen,light,cutoff);
            }
            if(clipped || tail<=best)continue;
            double area=0;
            boolean convex=true;
            for(int k=0;k<4;k++){
                int a=corners[k], b=corners[(k+1)%4], c=corners[(k+2)%4];
                int ax=a%width, ay=a/width,bx=b%width,by=b/width,cx=c%width,cy=c/width;
                convex &= (bx-ax)*(cy-by)-(by-ay)*(cx-bx)>0;
                area+=ax*by-ay*bx;
            }
            area/=2;
            if(!convex || tail<0.72*area || tail>1.12*area)continue;
            best=tail;result=new float[8];
            for(int k=0;k<4;k++){
                result[2*k]=((corners[k]%width)+(k==1||k==2?1f:0f))/width;
                result[2*k+1]=((corners[k]/width)+(k>=2?1f:0f))/height;
            }
        }
        return result;
    }
    private static int score(int i,int k,int w){
        int x=i%w,y=i/w;
        return switch(k){case 0->-x-y;case 1->x-y;case 2->x+y;default->y-x;};
    }
    private static int visit(int i,int tail,int[] q,boolean[] seen,int[] light,int cutoff){
        if(!seen[i]&&light[i]>=cutoff){seen[i]=true;q[tail++]=i;}
        return tail;
    }
}
