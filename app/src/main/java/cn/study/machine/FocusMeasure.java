package cn.study.machine;

import java.nio.ByteBuffer;

/** Measure local transitions on strokes, without averaging the white paper into the result. */
public final class FocusMeasure {
    private FocusMeasure() {}
    public static boolean isSharp(ByteBuffer y, int width, int height, int rowStride, int pixelStride) {
        if(width<16||height<16)return false;
        int samples=0, edges=0, strong=0;
        for(int row=height/8;row<height*7/8;row+=3){
            for(int col=width/8;col<width*7/8;col+=3){
                int i=row*rowStride+col*pixelStride;
                int center=y.get(i)&255;
                int gradient=Math.max(Math.abs(center-(y.get(i+pixelStride)&255)),
                                      Math.abs(center-(y.get(i+rowStride)&255)));
                samples++;
                if(gradient>=8)edges++;
                if(gradient>=36)strong++;
            }
        }
        return strong>=Math.max(8,samples/1200) && strong*6>=edges;
    }
}
