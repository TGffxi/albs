package io.github.gminustwo.albw;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.hardware.input.InputManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Android-only controls. A split MotionEvent stream keeps stick and buttons independent. */
final class TouchPad extends ViewGroup implements InputManager.InputDeviceListener {
    private static native void state(boolean active, int buttons, int x, int y);
    private static native void menuClick();
    private static native void bellClick();
    private static native void rawScreen(boolean on);
    private static final int LT=24, RT=25, MENU=26, SAVE=27, LOAD=28, MORE=29, SPIN=-4;
    private final AlbwActivity activity;
    private final SharedPreferences prefs;
    private final InputManager input;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Stick stick;
    private final Key[] keys;
    private final Key toggle;
    private boolean resumed, shown, autoHide, hiddenByPad, listening;
    private int size, opacity, inset, lift, travel, x, y;
    // Only the port's own overlay suspends touch controls. Guest menus are ordinary gameplay.
    private boolean appMenuOpen=true, rawOpen=false;
    private final float[] faceX=new float[4],faceY=new float[4];
    private final int[] faceSize=new int[4];
    private float u, face, shoulderW, shoulderH, tinyW, tinyH, edge, raise;

    TouchPad(AlbwActivity a) {
        super(a); activity=a;
        prefs=a.getSharedPreferences("albw_touch_v3",Context.MODE_PRIVATE);
        size=prefs.getInt("size",100); opacity=prefs.getInt("opacity",48);
        inset=prefs.getInt("inset",3); lift=prefs.getInt("lift",0);
        travel=prefs.getInt("travel",100);
        shown=prefs.getBoolean("shown",true); autoHide=prefs.getBoolean("auto",true);
        for(int i=0;i<4;i++){faceX[i]=prefs.getFloat("face_x_"+i,-1);faceY[i]=prefs.getFloat("face_y_"+i,-1);faceSize[i]=prefs.getInt("face_size_"+i,100);}
        input=(InputManager)a.getSystemService(Context.INPUT_SERVICE);
        setMotionEventSplittingEnabled(true); setClipChildren(false); setClipToPadding(false);
        setClickable(false); setFocusable(false);
        // Add the transparent half-screen stick FIRST: every later key has hit priority.
        stick=new Stick(); addView(stick);
        keys=new Key[]{new Key("A",0),new Key("B",1),new Key("X",3),new Key("Y",2),
            new Key("L",9),new Key("R",10),new Key("Gear",LT),new Key("Select",RT),
            new Key("Map",4),new Key("Start",6),new Key("Menu",MENU),
            new Key("↑",11),new Key("↓",12),new Key("←",13),new Key("→",14),
            new Key("Touch",7),new Key("Q.Save",SAVE),new Key("Q.Load",LOAD),
            new Key("FF",8),new Key("Spin",SPIN),new Key("More",MORE),new Key("Boots",9)};
        for(Key k:keys){
            addView(k);
            if(k.bit==MENU)k.setOnClickListener(v->{if(menuAvailable())menuClick();});
            if(k.bit==MORE)k.setOnClickListener(v->{if(rawOpen)setRaw(false);else if(controlsEnabled())moreMenu(k);});
        }
        toggle=new Key("Pad",-3); addView(toggle);
        toggle.setOnClickListener(v->{
            shown=!shown;prefs.edit().putBoolean("shown",shown).apply();
            refresh();
        });
        toggle.setOnLongClickListener(v->{settings();return true;});
        refresh();
    }
    private boolean active(){return resumed&&shown&&!hiddenByPad;}
    private boolean controlsEnabled(){return active()&&!appMenuOpen&&!rawOpen;}
    // The app menu must always have a touch escape, even if Pad is manually hidden.
    private boolean menuAvailable(){return resumed&&(appMenuOpen||active());}
    private void send(){
        int bits=0; for(Key k:keys)if(k.held&&k.bit!=MENU&&k.bit!=MORE)bits|=k.bit==SPIN?2:1<<k.bit;
        state(active(),bits,x,y);
    }
    private void clear(){x=y=0;stick.reset();for(Key k:keys)k.reset();send();}
    private void setRaw(boolean on){
        if(on&&!controlsEnabled())return;
        if(rawOpen==on)return;
        rawOpen=on;rawScreen(on);
        keys[20].setContentDescription(on?"Close second screen":"More second-screen functions");
        refresh();
    }
    private void moreMenu(View anchor){
        clear();
        android.widget.PopupMenu popup=new android.widget.PopupMenu(activity,anchor);
        popup.getMenu().add(0,1,0,"Original 2nd screen – all functions");
        popup.getMenu().add(0,2,1,"Bell – fast travel");
        popup.getMenu().add(0,3,2,"Map / Maiamai / pins / zoom");
        popup.setOnMenuItemClickListener(item->{
            if(!controlsEnabled())return false;
            if(item.getItemId()==2)bellClick();
            else setRaw(true);
            return true;
        });
        popup.show();
    }
    private void refresh(){
        hiddenByPad=false;
        if(autoHide)for(int id:InputDevice.getDeviceIds()){
            InputDevice d=InputDevice.getDevice(id);
            if(d!=null&&!d.isVirtual()&&((d.getSources()&InputDevice.SOURCE_GAMEPAD)==InputDevice.SOURCE_GAMEPAD||
               (d.getSources()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK)){hiddenByPad=true;break;}
        }
        if(rawOpen&&(!active()||appMenuOpen)){rawOpen=false;rawScreen(false);keys[20].setContentDescription("More second-screen functions");}
        clear();
        boolean enabled=controlsEnabled();
        stick.setVisibility(enabled?VISIBLE:GONE);
        for(Key k:keys)k.setVisibility((rawOpen?k.bit==MORE:(k.bit==MENU?menuAvailable():enabled))?VISIBLE:GONE);
        toggle.setVisibility(resumed&&!appMenuOpen&&!rawOpen?VISIBLE:GONE);requestLayout();invalidate();
    }
    void setMenuMode(int mode){
        boolean open=mode==2;
        if(appMenuOpen==open)return;
        appMenuOpen=open;refresh();
    }
    // In the app menu only the small Menu key is visible and hit-testable.
    // The non-clickable parent and GONE stick let every other tap reach SDL.
    void focusLost(){clear();}
    void resumePad(){resumed=true;if(input!=null&&!listening){input.registerInputDeviceListener(this,ui);listening=true;}refresh();}
    void pausePad(){resumed=false;refresh();if(input!=null&&listening){input.unregisterInputDeviceListener(this);listening=false;}}
    @Override public void onInputDeviceAdded(int id){refresh();}
    @Override public void onInputDeviceRemoved(int id){refresh();}
    @Override public void onInputDeviceChanged(int id){refresh();}
    interface Change{void set(int value);}
    private void slider(LinearLayout l,String label,int min,int max,int value,Change cb){
        TextView t=new TextView(activity);t.setText(label+": "+value+"%");l.addView(t);
        SeekBar s=new SeekBar(activity);s.setMax(max-min);s.setProgress(value-min);l.addView(s);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int v,boolean user){if(user){t.setText(label+": "+(v+min)+"%");cb.set(v+min);saveLayout();}}
        });
    }
    private void settings(){
        clear();LinearLayout l=new LinearLayout(activity);l.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(16*getResources().getDisplayMetrics().density);l.setPadding(p,p,p,p);
        slider(l,"Button size",75,125,size,v->size=v);
        slider(l,"Opacity",20,90,opacity,v->opacity=v);
        slider(l,"Side inset",1,9,inset,v->inset=v);
        slider(l,"Raise buttons",0,10,lift,v->lift=v);
        slider(l,"Stick travel (higher = less sensitive)",70,180,travel,v->travel=v);
        Switch sw=new Switch(activity);sw.setText("Hide with physical controller");sw.setChecked(autoHide);
        sw.setOnCheckedChangeListener((b,on)->{autoHide=on;prefs.edit().putBoolean("auto",on).apply();refresh();});l.addView(sw);
        android.widget.Button edit=new android.widget.Button(activity);edit.setText("Edit A / B / X / Y layout");
        l.addView(edit);edit.setOnClickListener(v->faceEditor());
        ScrollView scroll=new ScrollView(activity);scroll.addView(l);
        new AlertDialog.Builder(activity).setTitle("Touch gamepad").setView(scroll).setPositiveButton("Done",null)
           .setNeutralButton("Reset",(d,w)->{size=100;opacity=48;inset=3;lift=0;travel=100;resetFace();saveLayout();}).show();
    }
    private void saveLayout(){prefs.edit().putInt("size",size).putInt("opacity",opacity).putInt("inset",inset).putInt("lift",lift).putInt("travel",travel).apply();requestLayout();stick.invalidate();for(Key k:keys)k.invalidate();toggle.invalidate();}
    private void resetFace(){for(int i=0;i<4;i++){faceX[i]=faceY[i]=-1;faceSize[i]=100;}saveFace();}
    private void saveFace(){
        SharedPreferences.Editor e=prefs.edit();
        for(int i=0;i<4;i++)e.putFloat("face_x_"+i,faceX[i]).putFloat("face_y_"+i,faceY[i]).putInt("face_size_"+i,faceSize[i]);
        e.apply();requestLayout();
    }
    private float[] defaultFace(int i,int w,int h){
        float unit=Math.min(h,w/1.65f), f=unit*.137f*size/100f,d=f*.82f;
        float cx=w-unit*inset/100f-unit*.045f-f/2-d,cy=h-unit*lift/100f-unit*.065f-f/2-d;
        return new float[]{(cx+(i==0?d:i==3?-d:0))/w,(cy+(i==1?d:i==2?-d:0))/h};
    }
    private float pos(int i,boolean horizontal,int w,int h){
        float val=horizontal?faceX[i]:faceY[i];
        return val<0?defaultFace(i,w,h)[horizontal?0:1]:val;
    }
    private void faceEditor(){
        clear();
        LinearLayout l=new LinearLayout(activity);l.setOrientation(LinearLayout.VERTICAL);
        TextView hint=new TextView(activity);hint.setText("Tap a button to select it, drag to move it. Adjust its size below.");l.addView(hint);
        final SeekBar scale=new SeekBar(activity);scale.setMax(120);
        final TextView label=new TextView(activity);
        final class Preview extends View{
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);int selected=0;float dx,dy;boolean dragging,updating;
            Preview(){super(TouchPad.this.activity);setClickable(true);}
            float radius(int i){return Math.min(getHeight(),getWidth()/1.65f)*.137f*size/100f*faceSize[i]/200f;}
            float cx(int i){float r=radius(i);return Math.max(r,Math.min(getWidth()-r,pos(i,true,getWidth(),getHeight())*getWidth()));}
            float cy(int i){float r=radius(i);return Math.max(r,Math.min(getHeight()-r,pos(i,false,getWidth(),getHeight())*getHeight()));}
            void select(int i){selected=i;updating=true;scale.setProgress(faceSize[i]-50);label.setText(keys[i].label+" size: "+faceSize[i]+"%");updating=false;invalidate();}
            @Override protected void onDraw(Canvas c){
                c.drawColor(0xff283a2e);
                for(int i=0;i<4;i++){
                    float r=radius(i),x=cx(i),y=cy(i);
                    p.setStyle(Paint.Style.FILL);p.setColor(0xff353836);c.drawCircle(x,y,r,p);
                    p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(i==selected?3:1.5f);p.setColor(i==selected?0xffffd080:0xffaeb9af);c.drawCircle(x,y,r,p);
                    p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(r);
                    c.drawText(keys[i].label,x,y-(p.ascent()+p.descent())/2,p);
                }
            }
            @Override public boolean onTouchEvent(MotionEvent e){
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
                    int best=-1;float dist=Float.MAX_VALUE;
                    for(int i=0;i<4;i++){float d=(float)Math.hypot(e.getX()-cx(i),e.getY()-cy(i));if(d<=radius(i)+12&&d<dist){best=i;dist=d;}}
                    if(best<0)return true;select(best);dx=e.getX()-cx(best);dy=e.getY()-cy(best);dragging=true;return true;
                }
                if(e.getActionMasked()==MotionEvent.ACTION_MOVE&&dragging){
                    float r=radius(selected);
                    faceX[selected]=Math.max(r,Math.min(getWidth()-r,e.getX()-dx))/getWidth();
                    faceY[selected]=Math.max(r,Math.min(getHeight()-r,e.getY()-dy))/getHeight();
                    saveFace();invalidate();return true;
                }
                if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){dragging=false;saveFace();}
                return true;
            }
        }
        Preview preview=new Preview();int height=Math.max(100,Math.round(getHeight()*.49f));
        l.addView(preview,new LinearLayout.LayoutParams(-1,height));l.addView(label);l.addView(scale);
        scale.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){saveFace();}
            public void onProgressChanged(SeekBar s,int v,boolean user){if(user&&!preview.updating){faceSize[preview.selected]=v+50;label.setText(keys[preview.selected].label+" size: "+(v+50)+"%");saveFace();preview.invalidate();}}
        });
        preview.select(0);
        new AlertDialog.Builder(activity).setTitle("Individual face buttons").setView(l).setPositiveButton("Done",(d,w)->saveFace())
          .setNeutralButton("Reset",(d,w)->resetFace()).show();
    }
    private void measureOne(View v,float w,float h){v.measure(MeasureSpec.makeMeasureSpec(Math.max(1,Math.round(w)),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(Math.max(1,Math.round(h)),MeasureSpec.EXACTLY));}
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);setMeasuredDimension(w,h);
        u=Math.min(h,w/1.65f);face=u*.137f*size/100f;shoulderW=u*.31f*size/100f;shoulderH=u*.123f*size/100f;
        tinyH=u*.077f*size/100f;tinyW=Math.min(u*.18f*size/100f,w*.094f);
        edge=u*inset/100f;raise=u*lift/100f;
        measureOne(stick,w/2f,h);
        for(int i=0;i<keys.length;i++){
            if(i<4)measureOne(keys[i],face*faceSize[i]/100f,face*faceSize[i]/100f);
            else if(i<6)measureOne(keys[i],shoulderW,shoulderH);
            else if(i>=11&&i<=14)measureOne(keys[i],u*.085f*size/100f,u*.085f*size/100f);
            else if(i==20&&rawOpen)measureOne(keys[i],Math.max(tinyW,w*.16f),h*.085f);
            else if(i==21)measureOne(keys[i],tinyW*1.10f,face*.72f);
            else measureOne(keys[i],tinyW,tinyH);
        }
        measureOne(toggle,tinyW,tinyH);
    }
    private void place(View v,float cx,float cy){
        int a=v.getMeasuredWidth(),b=v.getMeasuredHeight();
        int left=Math.max(0,Math.min(getWidth()-a,Math.round(cx-a/2f))),top=Math.max(0,Math.min(getHeight()-b,Math.round(cy-b/2f)));
        v.layout(left,top,left+a,top+b);
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        int w=r-l,h=b-t;stick.layout(0,0,w/2,h);
        // 3DS geometry: X north, A east, B south, Y west.
        // Moderate diamond low/right, with thumb-safe margins rather than the absolute corner.
        float d=face*.82f, right=w-edge-u*.045f-face/2-d,cy=h-raise-u*.065f-face/2-d;
        for(int i=0;i<4;i++)place(keys[i],pos(i,true,w,h)*w,pos(i,false,w,h)*h);
        float top=edge+shoulderH/2;
        place(keys[4],edge+shoulderW/2,top);place(keys[5],w-edge-shoulderW/2,top);
        float dc=edge+u*.125f,dy=h-raise-edge-u*.12f,dd=u*.087f*size/100f;
        place(keys[11],dc,dy-dd);place(keys[12],dc,dy+dd);place(keys[13],dc-dd,dy);place(keys[14],dc+dd,dy);
        float gap=tinyW+u*.015f, mid=w/2f, bot=h-edge-tinyH/2;
        place(keys[8],mid-2*gap,top);place(keys[6],mid-gap,top);place(keys[10],mid,top);
        place(keys[15],mid+gap,top);place(toggle,mid+2*gap,top);
        place(keys[16],mid-2*gap,bot);place(keys[17],mid-gap,bot);place(keys[18],mid,bot);
        place(keys[7],mid+gap,bot);place(keys[9],mid+2*gap,bot);
        place(keys[19],right,cy-d-face/2-tinyH*.72f);
        if(rawOpen)place(keys[20],mid,h*.052f);
        else place(keys[20],mid-2*gap,top+shoulderH/2+tinyH/2+u*.012f);
        placeBoots(w,h);
    }
    // Boots is a second LB, with the same held/released state as L.
    // Prefer immediately left of Y, follow the customized face layout,
    // and avoid covering existing controls.
    private void placeBoots(int w,int h){
        Key boot=keys[21], yKey=keys[3], xKey=keys[2], aKey=keys[0], bKey=keys[1];
        float hw=boot.getMeasuredWidth()/2f,hh=boot.getMeasuredHeight()/2f;
        float gap=Math.max(4,u*.018f);
        float yx=(yKey.getLeft()+yKey.getRight())/2f, yy=(yKey.getTop()+yKey.getBottom())/2f;
        float[][] choices={
            {yKey.getLeft()-hw-gap,yy},
            {yKey.getLeft()-hw-gap,yKey.getTop()-hh-gap},
            {(xKey.getLeft()+xKey.getRight())/2f,xKey.getTop()-hh-gap},
            {xKey.getLeft()-hw-gap,(xKey.getTop()+xKey.getBottom())/2f},
            {aKey.getRight()+hw+gap,(aKey.getTop()+aKey.getBottom())/2f},
            {(bKey.getLeft()+bKey.getRight())/2f,bKey.getBottom()+hh+gap},
            {yKey.getLeft()-hw-gap,yKey.getBottom()+hh+gap}
        };
        for(float[] p:choices)if(bootsFree(p[0],p[1],hw,hh,w,h)){place(boot,p[0],p[1]);return;}
        float best=Float.MAX_VALUE,bx=0,by=0,step=Math.max(4,u*.025f);
        for(float cy=hh;cy<=h-hh;cy+=step)for(float cx=hw;cx<=w-hw;cx+=step){
            float dist=(cx-yx)*(cx-yx)+(cy-yy)*(cy-yy);
            if(dist<best&&bootsFree(cx,cy,hw,hh,w,h)){best=dist;bx=cx;by=cy;}
        }
        if(best<Float.MAX_VALUE)place(boot,bx,by);else place(boot,choices[0][0],choices[0][1]);
    }
    private boolean bootsFree(float cx,float cy,float hw,float hh,int w,int h){
        if(cx-hw<0||cy-hh<0||cx+hw>w||cy+hh>h)return false;
        for(int i=0;i<21;i++)if(overlaps(keys[i],cx,cy,hw,hh))return false;
        return !overlaps(toggle,cx,cy,hw,hh);
    }
    private boolean overlaps(View v,float cx,float cy,float hw,float hh){
        return cx-hw<v.getRight()+1&&cx+hw>v.getLeft()-1&&cy-hh<v.getBottom()+1&&cy+hh>v.getTop()-1;
    }
    private int alpha(){return Math.round(opacity*2.55f);}
    private void fill(Paint p,boolean down){p.setStyle(Paint.Style.FILL);p.setColor(Color.argb(Math.min(255,alpha()+(down?70:0)),28,29,30));}
    private void outline(Paint p,float h){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1.5f,h*.025f));p.setColor(Color.argb(Math.min(255,alpha()+75),235,228,215));}
    private final class Stick extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        int pointer=-1;float ox,oy,dx,dy;
        Stick(){super(TouchPad.this.activity);setClickable(true);setContentDescription("Floating analog stick");}
        void reset(){pointer=-1;dx=dy=0;invalidate();}
        void move(float px,float py){
            float radius=Math.max(1,u*.105f*travel/100f);
            dx=(px-ox)/radius;dy=(py-oy)/radius;float len=(float)Math.hypot(dx,dy);
            if(len>1){dx/=len;dy/=len;len=1;}
            float gain=len<=.07f?0:(len-.07f)/(.93f*len);
            x=Math.round(dx*gain*32767);y=Math.round(dy*gain*32767);send();invalidate();
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(!controlsEnabled())return false;int a=e.getActionMasked(),i=e.getActionIndex();
            if(a==MotionEvent.ACTION_DOWN||a==MotionEvent.ACTION_POINTER_DOWN){
                if(pointer<0){pointer=e.getPointerId(i);ox=e.getX(i);oy=e.getY(i);dx=dy=0;x=y=0;send();invalidate();}return true;
            }
            if(a==MotionEvent.ACTION_MOVE){int n=e.findPointerIndex(pointer);if(n>=0)move(e.getX(n),e.getY(n));return true;}
            if(a==MotionEvent.ACTION_CANCEL||((a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP)&&e.getPointerId(i)==pointer)){reset();x=y=0;send();}
            return true;
        }
        @Override protected void onDraw(Canvas c){
            if(pointer<0)return;float r=u*.136f*size/100f;
            fill(p,false);c.drawCircle(ox,oy,r,p);outline(p,r);c.drawCircle(ox,oy,r,p);
            p.setStyle(Paint.Style.FILL);p.setColor(Color.argb(Math.min(255,alpha()+95),205,205,202));
            c.drawCircle(ox+dx*r*.65f,oy+dy*r*.65f,r*.36f,p);
        }
    }
    private final class Key extends View{
        final String label;final int bit;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        int pointer=-1;boolean held;long began;
        final Runnable endSpin=()->{held=false;send();invalidate();};
        Key(String name,int b){super(TouchPad.this.activity);label=name;bit=b;setContentDescription(name);setClickable(true);}
        void reset(){ui.removeCallbacks(endSpin);pointer=-1;held=false;invalidate();}
        @Override public boolean onTouchEvent(MotionEvent e){
            if(bit==MENU)return menuAvailable()&&super.onTouchEvent(e);
            if(bit==MORE)return (rawOpen||controlsEnabled())&&super.onTouchEvent(e);
            if(appMenuOpen)return false;if(bit==-3)return super.onTouchEvent(e);if(!controlsEnabled())return false;
            int a=e.getActionMasked(),i=e.getActionIndex();
            if(a==MotionEvent.ACTION_DOWN||a==MotionEvent.ACTION_POINTER_DOWN){
                if(pointer<0){pointer=e.getPointerId(i);ui.removeCallbacks(endSpin);began=SystemClock.uptimeMillis();held=true;send();invalidate();}return true;
            }
            if(a==MotionEvent.ACTION_CANCEL||((a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP)&&e.getPointerId(i)==pointer)){
                pointer=-1;ui.removeCallbacks(endSpin);
                long wait=1500-(SystemClock.uptimeMillis()-began);
                if(bit==SPIN&&a!=MotionEvent.ACTION_CANCEL&&held&&wait>0){ui.postDelayed(endSpin,wait);return true;}
                held=false;send();invalidate();
            }return true;
        }
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),cx=w/2,cy=h/2;boolean round=bit>=0&&bit<=3;
            fill(p,held||isPressed());
            if(round)c.drawCircle(cx,cy,Math.min(cx,cy)-2,p);else c.drawRoundRect(2,2,w-2,h-2,h*.33f,h*.33f,p);
            outline(p,h);if(round)c.drawCircle(cx,cy,Math.min(cx,cy)-2,p);else c.drawRoundRect(2,2,w-2,h-2,h*.33f,h*.33f,p);
            p.setStyle(Paint.Style.FILL);p.setColor(Color.argb(Math.min(255,alpha()+120),250,247,240));
            String caption=bit==MORE&&rawOpen?"Close 2nd screen":label;
            p.setTextAlign(Paint.Align.CENTER);p.setTextSize(Math.min(h*(round?.54f:.48f),w/(Math.max(1,caption.length())*.62f+1)));
            c.drawText(caption,cx,cy-(p.ascent()+p.descent())/2,p);
        }
    }
}
