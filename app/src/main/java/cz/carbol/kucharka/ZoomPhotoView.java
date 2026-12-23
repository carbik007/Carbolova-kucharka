package cz.carbol.kucharka;

import android.content.Context;
import android.graphics.*;
import android.view.*;

/** Pinch, double tap, pan and accessible explicit zoom controls. */
final class ZoomPhotoView extends View {
    private final Bitmap photo;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final PhotoZoom transform=new PhotoZoom();
    private final ScaleGestureDetector pinch;
    private final GestureDetector gestures;
    private boolean multi;
    private float focusX,focusY;
    ZoomPhotoView(Context context,Bitmap bitmap){
        super(context);photo=bitmap;setContentDescription("Fotografie receptu. Zvětšete dvěma prsty nebo tlačítky.");
        setFocusable(true);setBackgroundColor(0xff171717);
        pinch=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScaleBegin(ScaleGestureDetector d){focusX=d.getFocusX();focusY=d.getFocusY();return true;}
            @Override public boolean onScale(ScaleGestureDetector d){
                transform.move(d.getFocusX()-focusX,d.getFocusY()-focusY);
                focusX=d.getFocusX();focusY=d.getFocusY();
                transform.scale(transform.zoom*d.getScaleFactor(),focusX,focusY);invalidate();return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
        gestures=new GestureDetector(context,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onDoubleTap(MotionEvent e){if(transform.zoom>1.05f)reset();else zoomTo(2.5f,e.getX(),e.getY());return true;}
            @Override public boolean onScroll(MotionEvent a,MotionEvent b,float dx,float dy){
                if(!multi&&!pinch.isInProgress()){transform.move(-dx,-dy);invalidate();}return true;
            }
        });
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){if(w>0&&h>0)transform.size(w,h,photo.getWidth(),photo.getHeight());}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float halfW=photo.getWidth()*transform.fit*transform.zoom/2,halfH=photo.getHeight()*transform.fit*transform.zoom/2;
        float cx=getWidth()/2f+transform.x,cy=getHeight()/2f+transform.y;
        c.drawBitmap(photo,null,new RectF(cx-halfW,cy-halfH,cx+halfW,cy+halfH),paint);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN)multi=false;
        if(e.getPointerCount()>1)multi=true;
        pinch.onTouchEvent(e);
        // Cancel the single-finger detector on pinch so it cannot produce a stray tap/scroll.
        if(action==MotionEvent.ACTION_POINTER_DOWN){MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);gestures.onTouchEvent(cancel);cancel.recycle();}
        if(!multi)gestures.onTouchEvent(e);
        return true;
    }
    private void zoomTo(float z,float x,float y){if(getWidth()>0&&getHeight()>0){transform.scale(z,x,y);invalidate();}}
    void zoomBy(float factor){zoomTo(transform.zoom*factor,getWidth()/2f,getHeight()/2f);}
    void reset(){transform.reset();invalidate();}
}
