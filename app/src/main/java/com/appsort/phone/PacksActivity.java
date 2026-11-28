package com.appsort.phone;

import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public final class PacksActivity extends Activity {
    private static final String[] TITLES={"Obsidian Coast","Alpine White","Cream Dunes","Burgundy Canyon"};
    private static final String[] TARGETS={"Home and Lock screens","Home screen","Lock screen"};
    private Style style;
    private LinearLayout page;
    private TextView access,apply;
    private int target;
    private boolean busy;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private SharedPreferences prefs(){return getSharedPreferences("studio",0);}
    @Override public void onCreate(Bundle state){super.onCreate(state);style=Style.read(this);target=prefs().getInt("destination",0);draw();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
    private TextView text(String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",0));return t;
    }
    private void heading(String title){TextView h=text(title,20,style.ink,true);h.setPadding(0,dp(16),0,dp(4));page.addView(h);}
    private TextView action(String title,Runnable click){
        TextView t=text(title,16,style.ink,true);t.setMinHeight(dp(48));t.setGravity(Gravity.CENTER_VERTICAL);t.setPadding(dp(15),dp(7),dp(10),dp(7));t.setBackground(shape(style.surface,13));
        t.setFocusable(true);t.setOnClickListener(v->click.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(5);page.addView(t,lp);return t;
    }
    private String file(boolean small){return style.name().toLowerCase(Locale.ROOT)+(small?"-small":"")+".jpg";}
    private float ratio(){android.util.DisplayMetrics m=new android.util.DisplayMetrics();getWindowManager().getDefaultDisplay().getRealMetrics(m);return (float)Math.min(m.widthPixels,m.heightPixels)/Math.max(m.widthPixels,m.heightPixels);}
    private void draw(){
        getWindow().setStatusBarColor(style.top);getWindow().setNavigationBarColor(style.base);
        getWindow().getDecorView().setSystemUiVisibility(style==Style.WHITE||style==Style.CREAM?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(style.top);page=new LinearLayout(this);page.setOrientation(1);page.setPadding(dp(16),dp(12),dp(16),dp(24));scroll.addView(page);setContentView(scroll);
        page.addView(text("Theme packs",30,style.ink,true));
        LinearLayout tabs=new LinearLayout(this);page.addView(tabs);
        for(Style item:Style.values()){
            TextView tab=text(item.title,13,item.ink,true);tab.setGravity(Gravity.CENTER);tab.setMinHeight(dp(46));
            GradientDrawable bg=shape(item.surface,12);if(item==style)bg.setStroke(dp(2),item.muted);tab.setBackground(bg);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(0,dp(10),dp(3),dp(8));tabs.addView(tab,lp);tab.setFocusable(true);
            tab.setOnClickListener(v->{if(busy)return;style=item;prefs().edit().putInt("theme",item.ordinal()).apply();MusicWidget.refresh(this);PackWidget.refresh(this);ShelfWidget.refresh(this);updateIcons();draw();});
        }
        LinearLayout hero=new LinearLayout(this);hero.setBackground(shape(style.shade,17));hero.setClipToOutline(true);hero.setGravity(Gravity.CENTER_VERTICAL);page.addView(hero);
        ImageView preview=new ImageView(this);preview.setScaleType(ImageView.ScaleType.CENTER_CROP);preview.setContentDescription(TITLES[style.ordinal()]+" screen crop");
        try(InputStream in=getAssets().open(file(true))){preview.setImageBitmap(BitmapFactory.decodeStream(in));}catch(IOException e){toast("Preview unavailable");}
        int height=dp(216);hero.addView(preview,new LinearLayout.LayoutParams(Math.round(height*ratio()),height));
        LinearLayout words=new LinearLayout(this);words.setOrientation(1);words.setPadding(dp(16),0,dp(10),0);hero.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        TextView name=text(TITLES[style.ordinal()],27,style.ink,false);name.setTypeface(Typeface.SERIF);words.addView(name);
        words.addView(text("1728 × 3840",13,style.muted,false));
        action(TARGETS[target]+"  ▾",()->{if(!busy)new AlertDialog.Builder(this).setTitle("Wallpaper destination").setSingleChoiceItems(TARGETS,target,(d,w)->{target=w;prefs().edit().putInt("destination",w).apply();d.dismiss();draw();}).show();});
        apply=action("Apply wallpaper",this::wallpaper);
        heading("Icons");action("Add themed app shortcut",this::icons);
        heading("Widgets");action("App Organizer  ·  Folders & dates",()->pin(ShelfWidget.class,"Organizer"));action("Album Cover  ·  Now Playing",()->pin(AlbumWidget.class,"Album"));
        action("Compact Strip  ·  Now Playing",()->pin(MiniWidget.class,"Mini"));action("Day & Time  ·  Clock",()->pin(ClockWidget.class,"Clock"));
        access=text("",14,style.muted,false);access.setPadding(0,dp(12),0,0);page.addView(access);
        action("Manage music access",()->new AlertDialog.Builder(this).setTitle("Follow your music player")
            .setMessage("Enable Notification access for AppSort Now Playing. AppSort uses active music sessions for titles, artwork and playback controls on this phone. You can turn access off in Settings.")
            .setPositiveButton("Open settings",(d,w)->{try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}catch(ActivityNotFoundException e){toast("Search Settings for Notification access");}}).setNegativeButton("Close",null).show());
        status();
    }
    private void status(){if(access!=null)access.setText(PackWidget.allowed(this)?"Music access enabled":"Enable music access to follow YouTube Music and other players.");}
    @Override protected void onResume(){super.onResume();status();PackWidget.refresh(this);}
    private void wallpaper(){
        WallpaperManager wm=WallpaperManager.getInstance(this);
        if(!wm.isWallpaperSupported()||!wm.isSetWallpaperAllowed()){toast("Your device currently blocks wallpaper changes");return;}
        if(busy)return;busy=true;apply.setText("Applying…");
        String asset=file(false);float ratio=ratio();int dest=target;
        worker.execute(()->{
            String message;
            try(InputStream in=getAssets().open(asset)){
                int w=1728,h=3840;int cw=Math.min(w,Math.round(h*ratio)),ch=Math.min(h,Math.round(w/ratio));
                int x=(w-cw)/2,y=(h-ch)/2;
                int flag=dest==1?WallpaperManager.FLAG_SYSTEM:dest==2?WallpaperManager.FLAG_LOCK:WallpaperManager.FLAG_SYSTEM|WallpaperManager.FLAG_LOCK;
                wm.setStream(in,new Rect(x,y,x+cw,y+ch),false,flag);message="Applied to "+TARGETS[dest];
            }catch(IOException|RuntimeException e){message="ColorOS could not apply that wallpaper";}
            final String result=message;runOnUiThread(()->{if(isDestroyed())return;busy=false;apply.setText("Apply wallpaper");toast(result);});
        });
    }
    private void pin(Class<?> type,String title){
        AppWidgetManager mgr=AppWidgetManager.getInstance(this);
        try{if(mgr.isRequestPinAppWidgetSupported()&&mgr.requestPinAppWidget(new ComponentName(this,type),null,null))return;}catch(RuntimeException ignored){}
        new AlertDialog.Builder(this).setTitle("Add AppSort "+title).setMessage("Pinch inward on your OPPO Home, open Widgets, then drag AppSort "+title+" into an empty space.").setPositiveButton("OK",null).show();
    }
    private void icons(){
        ShortcutManager sm=getSystemService(ShortcutManager.class);if(!sm.isRequestPinShortcutSupported()){toast("Your launcher does not support pinned shortcuts");return;}
        PackageManager pm=getPackageManager();
        List<ResolveInfo> entries=new ArrayList<>(pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0));entries.sort(new ResolveInfo.DisplayNameComparator(pm));
        ArrayList<String> labels=new ArrayList<>(),pkgs=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(ResolveInfo r:entries)if(seen.add(r.activityInfo.packageName)){labels.add(r.loadLabel(pm).toString());pkgs.add(r.activityInfo.packageName);}
        new AlertDialog.Builder(this).setTitle("Choose a shortcut").setItems(labels.toArray(new String[0]),(d,w)->{
            try{if(!sm.requestPinShortcut(shortcut(pkgs.get(w)),null))toast("The launcher declined the shortcut");}catch(Exception e){toast("Could not add shortcut");}
        }).show();
    }
    private ShortcutInfo shortcut(String pkg)throws PackageManager.NameNotFoundException{
        PackageManager pm=getPackageManager();ApplicationInfo app=pm.getApplicationInfo(pkg,0);
        Bitmap bitmap=Bitmap.createBitmap(144,144,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(style.surface);canvas.drawRoundRect(0,0,144,144,32,32,paint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2);paint.setColor(style.muted);canvas.drawRoundRect(4,4,140,140,30,30,paint);
        Drawable icon=app.loadIcon(pm).mutate();
        if(Build.VERSION.SDK_INT>=33&&icon instanceof AdaptiveIconDrawable&&((AdaptiveIconDrawable)icon).getMonochrome()!=null){
            icon=((AdaptiveIconDrawable)icon).getMonochrome().mutate();icon.setTint(style.ink);
        }else{
            ColorMatrix gray=new ColorMatrix();gray.setSaturation(0.12f);icon.setColorFilter(new ColorMatrixColorFilter(gray));
        }
        icon.setBounds(25,25,119,119);icon.draw(canvas);
        return new ShortcutInfo.Builder(this,"pack."+pkg).setShortLabel(app.loadLabel(pm)).setIcon(Icon.createWithBitmap(bitmap))
                .setIntent(new Intent(this,IconLaunch.class).setAction(Intent.ACTION_VIEW).putExtra("target",pkg)).build();
    }
    private void updateIcons(){
        ShortcutManager sm=getSystemService(ShortcutManager.class);ArrayList<ShortcutInfo> updates=new ArrayList<>();
        try{for(ShortcutInfo item:sm.getPinnedShortcuts())if(item.getId().startsWith("pack.")){
            try{updates.add(shortcut(item.getId().substring(5)));}catch(PackageManager.NameNotFoundException ignored){}
        }
        if(!updates.isEmpty()&&!sm.updateShortcuts(updates))toast("Android postponed the icon refresh");}catch(RuntimeException e){toast("Could not refresh pinned icons");}
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    @Override protected void onDestroy(){worker.shutdown();super.onDestroy();}
}
