package com.personal.studytracker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;

final class ConsistencyCalendarView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final YearMonth month;
    private final int[] levels;

    ConsistencyCalendarView(Context context, YearMonth month, int[] levels) {
        super(context);
        this.month = month;
        this.levels = levels.clone();
        setContentDescription("Study and habit activity for "
                + month.getMonth().getDisplayName(TextStyle.FULL, Locale.getDefault()));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cellWidth = getWidth() / 7f;
        float headerHeight = 28f * getResources().getDisplayMetrics().density;
        float cellHeight = (getHeight() - headerHeight) / 6f;
        float density = getResources().getDisplayMetrics().density;
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(11f * density);
        paint.setTypeface(android.graphics.Typeface.create(
                "sans-serif-medium", android.graphics.Typeface.NORMAL));
        paint.setColor(0xFFB6CCBD);
        String[] weekdays = {"M", "T", "W", "T", "F", "S", "S"};
        for (int col = 0; col < 7; col++) {
            canvas.drawText(weekdays[col], (col + .5f) * cellWidth,
                    headerHeight * .65f, paint);
        }

        int startColumn = month.atDay(1).getDayOfWeek().getValue() - 1;
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            int index = startColumn + day - 1;
            int row = index / 7;
            int column = index % 7;
            float left = column * cellWidth + cellWidth * .12f;
            float top = headerHeight + row * cellHeight + cellHeight * .12f;
            float right = (column + 1) * cellWidth - cellWidth * .12f;
            float bottom = headerHeight + (row + 1) * cellHeight - cellHeight * .12f;
            int level = day <= levels.length ? levels[day - 1] : 0;
            paint.setColor(level >= 3 ? 0xFFB8E3C5 : level == 2 ? 0xFF79B98A
                    : level == 1 ? 0xFF496E59 : 0xFF28463C);
            canvas.drawRoundRect(new RectF(left, top, right, bottom),
                    7f * density, 7f * density, paint);
            paint.setColor(level == 0 ? 0xFFB6CCBD : 0xFF102E27);
            paint.setTextSize(11f * density);
            float baseline = top + (bottom - top) / 2f
                    - (paint.ascent() + paint.descent()) / 2f;
            canvas.drawText(Integer.toString(day), (left + right) / 2f, baseline, paint);
        }
    }
}
