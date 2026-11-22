package com.personal.studytracker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

final class FocusGardenView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int completedMinutes;

    FocusGardenView(Context context, int completedMinutes) {
        super(context);
        this.completedMinutes = Math.max(0, completedMinutes);
        setContentDescription("A small garden that grows with your completed study time");
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();
        if (width <= 0 || height <= 0) return;

        paint.setColor(0x443F775C);
        canvas.drawRoundRect(new RectF(0, 0, width, height), 28, 28, paint);
        paint.setColor(0xFF527A5D);
        canvas.drawOval(new RectF(-width * .08f, height * .70f,
                width * 1.08f, height * 1.05f), paint);

        int plantCount = Math.min(12, 1 + completedMinutes / 15);
        float spacing = width / (plantCount + 1);
        for (int i = 0; i < plantCount; i++) {
            float x = spacing * (i + 1);
            float heightFactor = .28f + ((i * 37 + completedMinutes) % 46) / 100f;
            float top = height * (.72f - heightFactor);
            Path stem = new Path();
            stem.moveTo(x, height * .78f);
            stem.cubicTo(x - spacing * .12f, height * .62f,
                    x + spacing * .12f, top + height * .14f, x, top);
            paint.setColor(i % 3 == 0 ? 0xFFA8D69B : 0xFF8FCA9F);
            paint.setStrokeWidth(Math.max(2f, width * .006f));
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawPath(stem, paint);
            paint.setStyle(Paint.Style.FILL);
            drawLeaf(canvas, x - spacing * .12f, top + height * .12f,
                    spacing * .17f, height * .065f, -32f);
            drawLeaf(canvas, x + spacing * .12f, top + height * .24f,
                    spacing * .17f, height * .065f, 32f);
            if (completedMinutes >= 180) {
                paint.setColor(0xFFD8B875);
                canvas.drawCircle(x, top - height * .025f,
                        Math.max(2f, width * .012f), paint);
            }
        }
    }

    private void drawLeaf(Canvas canvas, float x, float y, float halfWidth,
                          float halfHeight, float rotation) {
        canvas.save();
        canvas.rotate(rotation, x, y);
        paint.setColor(0xFF9ED19D);
        canvas.drawOval(new RectF(x - halfWidth, y - halfHeight,
                x + halfWidth, y + halfHeight), paint);
        canvas.restore();
    }
}
