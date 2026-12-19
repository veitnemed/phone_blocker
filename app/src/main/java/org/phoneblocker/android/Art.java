package org.phoneblocker.android;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Small line icons and a scalable countdown dial. */
final class Art extends View {
    private final String icon;
    private final int ink;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float progress = 1;

    Art(Context context, String icon, int color) {
        super(context);
        this.icon = icon;
        ink = color;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void progress(float fraction) { progress = fraction; invalidate(); }

    private void stroke(int color, float width) {
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }
    private void dot(Canvas c, float x, float y, float r, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawCircle(x,y,r,p);
    }
    private void shield(Canvas c) {
        Path path = new Path();
        path.moveTo(12,2.1f); path.lineTo(20,5.1f); path.lineTo(20,11);
        path.quadTo(20,18,12,22); path.quadTo(4,18,4,11);
        path.lineTo(4,5.1f); path.close();
        c.drawPath(path,p);
        c.drawLine(9,12,11,14,p); c.drawLine(11,14,15.5f,9.5f,p);
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float side = Math.min(getWidth(),getHeight());
        c.translate((getWidth()-side)/2,(getHeight()-side)/2);
        c.scale(side/24,side/24);
        stroke(ink,1.85f);
        switch (icon) {
            case "timer":
                c.drawCircle(12,13,8,p); c.drawLine(10,2,14,2,p);
                c.drawLine(12,9,12,13,p); c.drawLine(12,13,15,14.7f,p);
                break;
            case "lock":
                c.drawRoundRect(5,10,19,21,3,3,p);
                c.drawArc(8,3,16,13,180,180,false,p);
                c.drawLine(8,8,8,10,p); c.drawLine(16,8,16,10,p);
                c.drawLine(12,14,12,17,p); break;
            case "apps":
                for (int x : new int[]{3,14}) for (int y : new int[]{3,14})
                    c.drawRoundRect(x,y,x+7,y+7,2,2,p);
                break;
            case "next":
                c.drawLine(9,6,15,12,p); c.drawLine(15,12,9,18,p); break;
            case "check":
                c.drawLine(5,12,10,17,p); c.drawLine(10,17,19,7,p); break;
            case "finger":
                for (int n=0;n<3;n++) {
                    int r=9-n*3;
                    c.drawArc(12-r,12-r,12+r,12+r,183,173,false,p);
                    c.drawLine(12+r,12,12+r-0.7f,15+n,p);
                    c.drawLine(12-r,12,12-r-1,15+n*2,p);
                }
                c.drawLine(12,12,11.4f,21,p); break;
            case "dial":
                stroke(0x32ffffff,1);
                c.drawCircle(12,12,10.7f,p);
                stroke(ink,1);
                c.drawArc(1.3f,1.3f,22.7f,22.7f,-90,360*progress,false,p);
                for (int i=0;i<36;i++) {
                    stroke(i%3==0 ? 0x99ffffff : 0x58ffffff,0.22f);
                    c.drawLine(12,3,12,i%3==0 ? 4.1f : 3.5f,p);
                    c.rotate(10,12,12);
                }
                double a = 2*Math.PI*progress-Math.PI/2;
                dot(c,12+10.7f*(float)Math.cos(a),12+10.7f*(float)Math.sin(a),0.94f,ink);
                c.scale(.50f,.50f,12,12);
                stroke(Color.WHITE,1.85f); shield(c); break;
            default: shield(c);
        }
    }
}
