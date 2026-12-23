package cz.carbol.kucharka;

import android.graphics.Bitmap;

/** Contrast-only preprocessing for experimental handwritten photo OCR. Never changes the original. */
final class HandwritingPhoto {
    static Bitmap enhance(Bitmap source) {
        int w=source.getWidth(),h=source.getHeight();
        int[] pixels=new int[w*h];
        source.getPixels(pixels,0,w,0,0,w,h);
        int[] hist=new int[256]; int blue=0;
        for(int p:pixels){
            int r=(p>>16)&255,g=(p>>8)&255,b=p&255;
            if(blueInk(r,g,b))blue++;
            hist[(77*r+150*g+29*b)>>8]++;
        }
        // Blue/purple pen on yellowed paper: distinguish ink from warm background and dark rules.
        boolean colored=blue>pixels.length/1000 && blue<pixels.length/4;
        int low=percentile(hist,pixels.length,0.015),high=percentile(hist,pixels.length,0.88);
        int range=Math.max(24,high-low);
        for(int i=0;i<pixels.length;i++){
            int p=pixels[i],r=(p>>16)&255,g=(p>>8)&255,b=p&255;
            int v;
            if(colored){
                int strength=Math.max(b-g,b-r);
                int contrast=Math.max(0,Math.min(255,(strength-3)*13));
                v=255-contrast;
            }else{
                int luminance=(77*r+150*g+29*b)>>8;
                v=Math.max(0,Math.min(255,(luminance-low)*255/range));
            }
            pixels[i]=0xff000000|(v<<16)|(v<<8)|v;
        }
        return Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
    }
    private static boolean blueInk(int r,int g,int b){return b-g>12 && b-r>3 && b<235;}
    private static int percentile(int[] histogram,int count,double fraction){
        int threshold=Math.max(1,(int)(count*fraction)),sum=0;
        for(int i=0;i<histogram.length;i++){sum+=histogram[i];if(sum>=threshold)return i;}
        return 255;
    }
}
