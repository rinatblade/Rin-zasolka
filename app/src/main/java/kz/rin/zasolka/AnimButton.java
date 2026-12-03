package kz.rin.zasolka;

import android.content.Context;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

/**
 * Кнопка с анимацией: при нажатии "вдавливается", при отпускании пружинит обратно.
 */
public class AnimButton extends TextView {

    public AnimButton(Context context) {
        super(context);
        setClickable(true);
        setFocusable(true);
        setGravity(Gravity.CENTER);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                animate().cancel();
                animate()
                        .scaleX(0.92f)
                        .scaleY(0.92f)
                        .alpha(0.82f)
                        .setDuration(90)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                animate().cancel();
                animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .alpha(1f)
                        .setDuration(280)
                        .setInterpolator(new OvershootInterpolator(3.2f))
                        .start();
                break;
            default:
                break;
        }
        return super.onTouchEvent(e);
    }
}
