package studio.l6;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.RadioButton;

/** Real, checkable Android views. Touch bounds and visual bounds share the same layout. */
final class BankButton extends RadioButton {
    BankButton(Surface parent,int bank){
        super(parent.getContext());
        setButtonDrawable(null);
        setPadding(0,0,0,0);
        setMinWidth(0);setMinHeight(0);
        setGravity(Gravity.CENTER);
        setTypeface(Typeface.DEFAULT_BOLD);
        setSingleLine();
        setText(Studio.BANK[bank]);
        setContentDescription("Banco "+Studio.BANK[bank]);
        setOnClickListener(v->parent.select(bank));
    }
    private GradientDrawable face(int color,int edge){
        GradientDrawable d=new GradientDrawable();
        d.setCornerRadius(getHeight()*.14f);
        d.setStroke(Math.max(1,getHeight()/30),edge);
        d.setColor(color);
        return d;
    }
    protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        setTextSize(TypedValue.COMPLEX_UNIT_PX,Math.min(w*.17f,h*.34f));
        StateListDrawable bg=new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_pressed},face(Surface.BLUE,Surface.TEXT));
        bg.addState(new int[]{android.R.attr.state_checked},face(Surface.GREEN,Surface.GREEN));
        bg.addState(new int[0],face(Surface.KEY,Surface.EDGE));
        setBackground(bg);
    }
    void highlight(boolean selected){
        setChecked(selected);
        setTextColor(selected?Surface.BG:Surface.TEXT);
    }
}
