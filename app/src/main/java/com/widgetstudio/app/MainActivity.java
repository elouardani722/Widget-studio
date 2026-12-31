package com.widgetstudio.app;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.content.*;
import java.util.*;

public class MainActivity extends Activity {
    private EditorView editor;
    private LinearLayout root;
    private int count = 0;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(15, 18, 28));
        getWindow().setNavigationBarColor(Color.rgb(15, 18, 28));
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(15,18,28));
        setContentView(root);

        TextView title = new TextView(this);
        title.setText("WIDGET STUDIO");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(18,18,18,12);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("صمّم الواجهة ديالك بسهولة");
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setTextSize(14);
        subtitle.setPadding(18,0,18,12);
        root.addView(subtitle);

        LinearLayout tools = new LinearLayout(this);
        tools.setPadding(10,4,10,8);
        tools.setGravity(Gravity.CENTER);
        root.addView(tools);
        addTool(tools, "＋ نص", () -> { editor.addItem("TEXT"); });
        addTool(tools, "□ شكل", () -> { editor.addItem("SHAPE"); });
        addTool(tools, "◷ ساعة", () -> { editor.addItem("CLOCK"); });

        editor = new EditorView(this);
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-1,0,1);
        ep.setMargins(12,4,12,8);
        root.addView(editor, ep);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setPadding(12,6,12,14);
        bottom.setGravity(Gravity.CENTER);
        root.addView(bottom);
        addTool(bottom, "حذف المحدد", () -> editor.removeSelected());
        addTool(bottom, "تصدير المشروع", () -> exportProject());
    }

    private void addTool(LinearLayout parent, String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(11);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        parent.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private void exportProject() {
        String json = editor.toJson();
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "Widget Studio project");
        send.putExtra(Intent.EXTRA_TEXT, json);
        startActivity(Intent.createChooser(send, "حفظ أو مشاركة المشروع"));
    }

    static class Item {
        String type, text;
        float x,y;
        Item(String t, float px, float py) {
            type=t; x=px; y=py;
            text=t.equals("TEXT") ? "نص جديد" : t.equals("CLOCK") ? "12:45" : "";
        }
    }

    class EditorView extends View {
        Paint p = new Paint(3);
        ArrayList<Item> items = new ArrayList<>();
        int selected = -1;
        float downX, downY;
        EditorView(Context c) { super(c); setLayerType(View.LAYER_TYPE_SOFTWARE,null); setBackgroundColor(Color.rgb(30,35,50)); }
        void addItem(String type) {
            items.add(new Item(type, getWidth()/2f, 120 + items.size()*65));
            selected=items.size()-1; invalidate();
        }
        void removeSelected() {
            if(selected>=0 && selected<items.size()) { items.remove(selected); selected=-1; invalidate(); }
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            p.setColor(Color.rgb(45,52,72)); p.setStyle(Paint.Style.FILL);
            c.drawRoundRect(18,18,getWidth()-18,getHeight()-18,24,24,p);
            p.setColor(Color.rgb(85,96,125)); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2);
            c.drawRoundRect(34,34,getWidth()-34,getHeight()-34,18,18,p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.LTGRAY); p.setTextSize(13);
            c.drawText("مساحة التصميم — اضغط على عنصر لتحريكه", 48, 62, p);
            for(int i=0;i<items.size();i++) {
                Item it=items.get(i);
                p.setColor(i==selected ? Color.rgb(90,170,255) : Color.WHITE);
                if(it.type.equals("SHAPE")) c.drawRoundRect(it.x-42,it.y-24,it.x+42,it.y+24,12,12,p);
                else {
                    p.setTextSize(it.type.equals("CLOCK")?28:22);
                    c.drawText(it.text,it.x-45,it.y+8,p);
                }
                if(i==selected) {
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2);
                    c.drawRect(it.x-55,it.y-32,it.x+65,it.y+32,p);
                    p.setStyle(Paint.Style.FILL);
                }
            }
            if(items.isEmpty()) {
                p.setColor(Color.GRAY); p.setTextSize(16);
                c.drawText("استعمل الأزرار لإضافة عناصر", 55, getHeight()/2f, p);
            }
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            float x=e.getX(), y=e.getY();
            if(e.getAction()==MotionEvent.ACTION_DOWN) {
                downX=x; downY=y; selected=-1;
                for(int i=items.size()-1;i>=0;i--) {
                    Item it=items.get(i);
                    if(Math.abs(x-it.x)<70 && Math.abs(y-it.y)<45) { selected=i; break; }
                }
                invalidate(); return true;
            }
            if(e.getAction()==MotionEvent.ACTION_MOVE && selected>=0) {
                Item it=items.get(selected); it.x=x; it.y=y; invalidate(); return true;
            }
            return true;
        }
        String toJson() {
            StringBuilder s=new StringBuilder("{\n  \"app\": \"Widget Studio\",\n  \"items\": [");
            for(int i=0;i<items.size();i++) {
                Item it=items.get(i);
                if(i>0)s.append(",");
                s.append("\n    {\"type\":\"").append(it.type).append("\",\"x\":").append((int)it.x)
                 .append(",\"y\":").append((int)it.y).append(",\"text\":\"").append(it.text).append("\"}");
            }
            return s.append("\n  ]\n}").toString();
        }
    }
}
