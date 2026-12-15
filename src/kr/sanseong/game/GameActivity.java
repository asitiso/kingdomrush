package kr.sanseong.game;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

/** An offline, immersive Android activity. All game input and drawing are native. */
public final class GameActivity extends Activity {
    private CommandScreen game;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        // Allow a large display to grant the whole window, including when rotation is locked.
        if (getResources().getConfiguration().smallestScreenWidthDp < 600 && !isInMultiWindowMode()) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        game = new CommandScreen(this, state);
        setContentView(new LandscapeFrame(game));
        immerse();
    }

    /** Keep the same landscape coordinates for drawing, native controls and touch dispatch. */
    private static final class LandscapeFrame extends ViewGroup {
        private final CommandScreen child;
        LandscapeFrame(CommandScreen game) {
            super(game.getContext());
            child=game;
            child.setPivotX(0);
            child.setPivotY(0);
            addView(child, LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
        }
        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int w=MeasureSpec.getSize(widthSpec), h=MeasureSpec.getSize(heightSpec);
            boolean turn=w<h;
            setMeasuredDimension(w,h);
            child.turnScreen(turn);
            child.measure(MeasureSpec.makeMeasureSpec(turn?h:w,MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(turn?w:h,MeasureSpec.EXACTLY));
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b) {
            boolean turn=r-l<b-t;
            child.layout(0,0,child.getMeasuredWidth(),child.getMeasuredHeight());
            child.setRotation(turn?90:0);
            child.setTranslationX(turn?r-l:0);
        }
    }

    private void immerse() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController bars = getWindow().getInsetsController();
            if (bars != null) {
                bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                bars.hide(WindowInsets.Type.systemBars());
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
        }
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) immerse();
    }
    @Override protected void onPause() {
        game.suspendGame();
        super.onPause();
    }
    @Override protected void onResume() {
        super.onResume();
        if (game != null) game.wake();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        game.remember(state);
    }
    @Override protected void onDestroy() {
        game.close();
        super.onDestroy();
    }
    @Override public void onBackPressed() {
        if (!game.back()) super.onBackPressed();
    }
}
