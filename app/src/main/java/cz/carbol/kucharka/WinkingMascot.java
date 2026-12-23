package cz.carbol.kucharka;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Draws the existing mascot with an animated right eyelid (left from the viewer). */
final class WinkingMascot extends View {
    private final Bitmap mascot;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path lid = new Path(), closedEye = new Path();
    private float wink;
    WinkingMascot(Context context) {
        super(context);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        mascot = BitmapFactory.decodeResource(getResources(), R.drawable.mascot, options);
        // Coordinates in the original 384 x 384 illustration. Keep eyebrow and cheek unchanged.
        lid.moveTo(117,192); lid.cubicTo(125,179,143,171,156,172);
        lid.cubicTo(170,170,181,179,181,190);
        lid.cubicTo(180,201,161,205,147,205);
        lid.cubicTo(134,204,122,200,117,192); lid.close();
        closedEye.moveTo(122,193); closedEye.cubicTo(137,201,158,201,176,185);
        setContentDescription("Karikatura dědečka");
    }
    void setWink(float fraction) { wink = Math.max(0, Math.min(1, fraction)); invalidate(); }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float scale = Math.min(getWidth(), getHeight()) / 384f;
        canvas.save();
        canvas.translate((getWidth()-384*scale)/2f,(getHeight()-384*scale)/2f);
        canvas.scale(scale,scale);
        paint.setAlpha(255);paint.setStyle(Paint.Style.FILL);
        canvas.drawBitmap(mascot,null,new RectF(0,0,384,384),paint);
        if(wink>0){
            int alpha=Math.round(255*wink);
            paint.setColor(0xfffbb684);paint.setAlpha(alpha);
            canvas.drawPath(lid,paint);
            paint.setColor(0xff573609);paint.setAlpha(alpha);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3.9f);paint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawPath(closedEye,paint);
            paint.setStyle(Paint.Style.FILL);paint.setAlpha(255);
        }
        canvas.restore();
    }
}
