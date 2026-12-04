import cn.study.machine.PageOutline;
import java.util.Arrays;

public class PageOutlineTest {
    public static void main(String[] args) {
        int w=180,h=120;
        int[] pixels=new int[w*h];
        int[] px={32,151,164,18},py={16,24,102,95};
        for(int y=0;y<h;y++) for(int x=0;x<w;x++){
            boolean inside=true;
            for(int k=0;k<4;k++){
                int j=(k+1)%4;
                inside &= (px[j]-px[k])*(y-py[k])-(py[j]-py[k])*(x-px[k])>=0;
            }
            pixels[y*w+x]=inside?0xffededed:0xff444444;
        }
        for(int y=40;y<80;y+=9)Arrays.fill(pixels,y*w+52,y*w+120,0xff333333);
        float[] corners=PageOutline.find(pixels,w,h);
        if(corners==null)throw new AssertionError("Missing sheet");
        for(int i=0;i<4;i++) if(Math.abs(corners[2*i]*w-px[i])>2||Math.abs(corners[2*i+1]*h-py[i])>2)throw new AssertionError("Incorrect corner");
        Arrays.fill(pixels,0xffffffff);
        if(PageOutline.find(pixels,w,h)!=null)throw new AssertionError("White scan cropped");
        Arrays.fill(pixels,0xff111111);
        for(int y=10;y<100;y++)Arrays.fill(pixels,y*w,y*w+130,0xfffafafa);
        if(PageOutline.find(pixels,w,h)!=null)throw new AssertionError("Clipped page accepted");
        System.out.println("Passed four-corner tolerance, uniform scan and clipped-page fallback.");
    }
}
