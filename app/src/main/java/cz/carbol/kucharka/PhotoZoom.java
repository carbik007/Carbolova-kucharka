package cz.carbol.kucharka;

/** Coordinates relative to the fit-centred image; independent of Android for unit tests. */
final class PhotoZoom {
    static final float MAX=6f;
    float zoom=1f,x=0f,y=0f;
    float viewportW,viewportH,imageW,imageH,fit=1;
    void size(float vw,float vh,float iw,float ih){
        viewportW=vw;viewportH=vh;imageW=iw;imageH=ih;
        fit=Math.min(vw/iw,vh/ih);reset();
    }
    void reset(){zoom=1;x=0;y=0;}
    void scale(float target,float fx,float fy){
        float next=Math.max(1,Math.min(MAX,target));
        float ratio=next/zoom;
        x=(x-fx+viewportW/2)*ratio+fx-viewportW/2;
        y=(y-fy+viewportH/2)*ratio+fy-viewportH/2;
        zoom=next;clamp();
    }
    void move(float dx,float dy){x+=dx;y+=dy;clamp();}
    void clamp(){
        float maxX=Math.max(0,(imageW*fit*zoom-viewportW)/2);
        float maxY=Math.max(0,(imageH*fit*zoom-viewportH)/2);
        x=Math.max(-maxX,Math.min(maxX,x));y=Math.max(-maxY,Math.min(maxY,y));
    }
}
