import cn.study.machine.FocusMeasure;
import java.nio.ByteBuffer;
import java.util.Arrays;
public class FocusTest {
    public static void main(String[] args) {
        int w=640,h=480,stride=672;
        byte[] y=new byte[stride*h]; Arrays.fill(y,(byte)245);
        if(FocusMeasure.isSharp(ByteBuffer.wrap(y),w,h,stride,1))throw new AssertionError("Blank page");
        for(int x=211;x<=319;x+=12)for(int j=217;j<253;j++)Arrays.fill(y,j*stride+x,j*stride+x+4,(byte)24);
        if(!FocusMeasure.isSharp(ByteBuffer.wrap(y),w,h,stride,1))throw new AssertionError("Sparse sharp strokes");
        byte[] soft=new byte[y.length];
        for(int j=0;j<h;j++)for(int x=0;x<w;x++){
            int sum=0,count=0;
            for(int k=Math.max(0,x-6);k<=Math.min(w-1,x+6);k++){sum+=y[j*stride+k]&255;count++;}
            soft[j*stride+x]=(byte)(sum/count);
        }
        byte[] blurred=new byte[y.length];
        for(int j=0;j<h;j++)for(int x=0;x<w;x++){
            int sum=0,count=0;
            for(int k=Math.max(0,j-6);k<=Math.min(h-1,j+6);k++){sum+=soft[k*stride+x]&255;count++;}
            blurred[j*stride+x]=(byte)(sum/count);
        }
        if(FocusMeasure.isSharp(ByteBuffer.wrap(blurred),w,h,stride,1))throw new AssertionError("Defocused strokes");
        System.out.println("Passed blank page, sparse sharp strokes and defocused strokes with row padding.");
    }
}
