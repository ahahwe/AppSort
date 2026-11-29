package com.appsort.phone;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import java.text.Collator;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private int WHITE, MUTED, LILAC;
    private Style style;
    private boolean grouped;
    private SharedPreferences studio() { return getSharedPreferences("studio",0); }
    private void chooseTheme() { startActivity(new Intent(this,PacksActivity.class)); }
    private static final String[] SORTS = {"Name A–Z", "Name Z–A", "Oldest first", "Newest first"};
    private final ArrayList<InstalledApp> apps = new ArrayList<>(), visible = new ArrayList<>();
    private final LinkedHashSet<String> selected = new LinkedHashSet<>(), kept = new LinkedHashSet<>();
    private final ArrayDeque<String> queue = new ArrayDeque<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final LruCache<String, Drawable> icons = new LruCache<>(60);
    private final Collator collator = Collator.getInstance();
    private TextView count, sortLabel, empty, review;
    private EditText search;
    private ListView list;
    private ScrollView folders;
    private AppFolder openedFolder;
    private TextView navigation;
    private AppAdapter adapter;
    private String pending;
    private int mode;
    private volatile int generation;
    private boolean showComponents;
    private boolean home, ready, cleanup;
    private final BroadcastReceiver packagesChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { icons.evictAll(); load(); }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        home = this instanceof HomeActivity;
        cleanup = this instanceof SwipeCleanerActivity;
        style = Style.read(this); WHITE=style.ink; MUTED=style.muted; LILAC=style.ink;
        grouped = studio().getBoolean("grouped",true);
        collator.setStrength(Collator.SECONDARY);
        showComponents = getPreferences(0).getBoolean("components", false);
        mode = studio().getInt("sort", 0);
        kept.addAll(getSharedPreferences("organizer", 0).getStringSet("kept", Collections.emptySet()));
        SharedPreferences oldProtection=getSharedPreferences("swipe_protected",0);
        if (!studio().getBoolean("importedProtection",false)) {
            for (Map.Entry<String,?> entry : oldProtection.getAll().entrySet())
                if (Boolean.TRUE.equals(entry.getValue())) kept.add(entry.getKey());
            kept.addAll(getPreferences(0).getStringSet("kept",Collections.emptySet()));
            getSharedPreferences("organizer",0).edit().putStringSet("kept",new HashSet<>(kept)).apply();
            studio().edit().putBoolean("importedProtection",true).apply();
        }
        if (state != null) {
            selected.addAll(state.getStringArrayList("selected"));
            queue.addAll(state.getStringArrayList("queue"));
            pending = state.getString("pending");
            String savedFolder = state.getString("folder");
            if (savedFolder != null) openedFolder = AppFolder.valueOf(savedFolder);
        }
        getWindow().setStatusBarColor(style.top);
        if(style==Style.CREAM || style==Style.WHITE)getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        getWindow().setNavigationBarColor(style.base);
        LinearLayout root = column();
        root.setFocusableInTouchMode(true);
        root.setPadding(dp(16), dp(8), dp(16), dp(8));
        root.setBackground(shape(style.top, style.base, 0));
        setContentView(root);

        LinearLayout titleBar = line();
        TextView title = label(home ? "AppSort Home" : cleanup ? "Swipe cleanup" : "AppSort", 30, WHITE, true);
        titleBar.addView(title, weight());
        TextView menu = action("More", this::options);
        titleBar.addView(menu);
        root.addView(titleBar);
        if (!cleanup) root.addView(action("Apply to OPPO Home", this::chooseTheme));
        search = new EditText(this);
        search.setHint("Search apps"); search.setSingleLine(); search.setTextSize(16);
        search.setTextColor(WHITE); search.setHintTextColor(MUTED);
        search.setBackground(shape(style.surface, style.shade, 14));
        search.setPadding(dp(14), 0, dp(14), 0);
        root.addView(search, new LinearLayout.LayoutParams(-1, dp(48)));
        LinearLayout controls = line();
        sortLabel = action(SORTS[mode], this::chooseSort);
        controls.addView(sortLabel, weight());
        navigation = action("Organize", () -> {
            ShelfWidget.refresh(this);
            if (!home) startActivity(new Intent(this, HomeActivity.class));
            else if (openedFolder != null || search.length() > 0) resetHomeSearch();
            else { filter(); folders.scrollTo(0,0); toast("Home organized"); }
        });
        controls.addView(navigation, weight());
        root.addView(controls);
        if (home) {
            TextView makeHome = action("Set as default Home",this::chooseHome);
            if (!isDefaultHome()) root.addView(makeHome);
        }
        count = label("Loading installed apps…", 13, MUTED, false);
        count.setPadding(dp(4), dp(3), 0, dp(6));
        root.addView(count);
        FrameLayout body = new FrameLayout(this);
        list = new ListView(this);
        list.setDivider(null); list.setSelector(android.R.color.transparent);
        adapter = new AppAdapter(); list.setAdapter(adapter); body.addView(list);
        empty = label("", 16, MUTED, false); empty.setGravity(Gravity.CENTER);
        body.addView(empty); list.setEmptyView(empty);
        if (home) {
            folders = new ScrollView(this);
            body.addView(folders);
        }
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        if (!home && !cleanup) {
            review = action("Review uninstall", this::reviewSelection);
            review.setBackground(shape(style.surface, style.shade, 14));
            root.addView(review, new LinearLayout.LayoutParams(-1, -2));
        }
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int st,int c,int a) {}
            public void onTextChanged(CharSequence s,int st,int before,int c) { filter(); }
            public void afterTextChanged(Editable e) {}
        });
        if (state != null) search.setText(state.getString("search", ""));
        IntentFilter changes = new IntentFilter();
        changes.addAction(Intent.ACTION_PACKAGE_ADDED); changes.addAction(Intent.ACTION_PACKAGE_REMOVED);
        changes.addAction(Intent.ACTION_PACKAGE_CHANGED); changes.addDataScheme("package");
        registerReceiver(packagesChanged, changes);
    }

    private boolean isDefaultHome() {
        ResolveInfo target = getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);
        return target!=null && target.activityInfo!=null && getPackageName().equals(target.activityInfo.packageName);
    }
    private void chooseSort() {
        boolean[] useFolders={grouped};
        int[] order={mode};
        LinearLayout panel=column();
        RadioGroup choices=new RadioGroup(this); panel.addView(choices);
        for(int k=0;k<SORTS.length;k++){
            final int index=k;
            RadioButton option=new RadioButton(this); option.setText(SORTS[k]);choices.addView(option);
            option.setChecked(k==mode);option.setOnClickListener(v->order[0]=index);
        }
        CheckBox fold=new CheckBox(this);fold.setText("Group into category folders");fold.setChecked(grouped);panel.addView(fold);
        fold.setOnCheckedChangeListener((v,on)->useFolders[0]=on);
        new AlertDialog.Builder(this).setTitle("Home arrangement").setView(panel)
                .setPositiveButton("Apply",(dialog,which)->{
                    grouped=useFolders[0];openedFolder=null;
                    studio().edit().putBoolean("grouped",grouped).apply();setSort(order[0]);
                }).show();
    }
    private void setSort(int value) {
        mode = value; studio().edit().putInt("sort", value).apply();
        ShelfWidget.refresh(this);sortLabel.setText(SORTS[value]); filter(); list.setSelection(0);
    }
    private void options() {
        String[] items = home ? new String[]{"Open organizer", "Default home settings", "Theme"}
                : new String[]{"Select all shown", "Deselect all", "Use AppSort Home", "Storage details", "Swipe controls", showComponents ? "Hide system components" : "Show system components", "Theme", "Silent swipe with Shizuku", "Swipe cleanup"};
        new AlertDialog.Builder(this).setItems(items, (dialog, which) -> {
            if (home) {
                if (which == 0) startActivity(new Intent(this, MainActivity.class));
                else if(which==1) chooseHome(); else chooseTheme();
                return;
            }
            switch (which) {
                case 0: for (InstalledApp app : visible) if (canSelect(app)) selected.add(app.id); refresh(); break;
                case 1: selected.clear(); refresh(); break;
                case 2: chooseHome(); break;
                case 3: new AlertDialog.Builder(this).setTitle("Storage sizes")
                        .setMessage("APK size includes the installed app package and its splits. Allow usage access to include app data and cache in the total.")
                        .setNegativeButton("Close", null).setPositiveButton("Usage access", (d,w) -> safeStart(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))).show(); break;
                case 4: new AlertDialog.Builder(this).setTitle("Organize your apps")
                        .setMessage("Swipe left to uninstall. Swipe right to protect it. Hold a row for more actions. Tap an app to open it.")
                        .setPositiveButton("Got it", null).show(); break;
                case 8: safeStart(new Intent(this,SwipeCleanerActivity.class)); break;
                case 6: chooseTheme(); break;
                case 7:
                    try {
                        if(rikka.shizuku.Shizuku.pingBinder()){
                            if(rikka.shizuku.Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED)toast("Shizuku is authorized");
                            else rikka.shizuku.Shizuku.requestPermission(77);
                        } else toast("Start Shizuku to enable silent swipes");
                    } catch(RuntimeException e){toast("Shizuku is unavailable");}
                    break;
                case 5: showComponents = !showComponents;
                    getPreferences(0).edit().putBoolean("components", showComponents).apply();
                    filter(); break;
            }
        }).show();
    }
    private void chooseHome() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
            return;
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            // Some vendor builds expose the role picker instead of Home settings.
        }
        if (Build.VERSION.SDK_INT >= 29) {
            RoleManager roles = getSystemService(RoleManager.class);
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)) {
                try { startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME),54);return; }
                catch(RuntimeException ignored){}
            }
        }
        homeSettings();
    }
    private void homeSettings(){
        for(String name:new String[]{Settings.ACTION_HOME_SETTINGS, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, Settings.ACTION_SETTINGS}){
            try{startActivity(new Intent(name));return;}catch(ActivityNotFoundException | SecurityException ignored){}
        }
    }
    private void safeStart(Intent intent) {
        try { startActivity(intent); } catch (RuntimeException ex) { toast("This action is unavailable on this device"); }
    }
    private void load() {
        int ticket = ++generation;
        worker.execute(() -> {
            if (isDestroyed() || ticket != generation) return;
            PackageManager pm = getPackageManager();
            Set<String> launchers = new HashSet<>();
            Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            for (ResolveInfo info : pm.queryIntentActivities(main, 0)) launchers.add(info.activityInfo.packageName);
            boolean allowed = getSystemService(AppOpsManager.class).checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED;
            ArrayList<InstalledApp> found = new ArrayList<>();
            for (PackageInfo p : pm.getInstalledPackages(0)) {
                if (Thread.currentThread().isInterrupted() || ticket != generation) return;
                boolean launcher = launchers.contains(p.packageName);
                if (p.applicationInfo != null && (!home || launcher))
                    found.add(new InstalledApp(this, p, allowed, launcher));
            }
            runOnUiThread(() -> {
                if (isDestroyed() || ticket != generation) return;
                Set<String> removable = new HashSet<>();
                for (InstalledApp app : found) if (canSelect(app)) removable.add(app.id);
                selected.retainAll(removable); apps.clear(); apps.addAll(found); ready = true; filter();
            });
        });
    }
    private void filter() {
        String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        visible.clear();
        for (InstalledApp app : apps)
            if ((!cleanup || (canSelect(app) && app.launchable)) && (app.launchable || !app.locked || showComponents)
                    && (!home || openedFolder == null || !query.isEmpty() || openedFolder == app.folder)
                    && (app.name.toLowerCase(Locale.ROOT).contains(query) || app.id.toLowerCase(Locale.ROOT).contains(query))) visible.add(app);
        visible.sort((a,b) -> {
            return AppOrder.compare(mode, collator, a.name, b.name, a.installed, b.installed, a.id, b.id);
        });
        refresh();
    }
    private void refresh() {
        adapter.notifyDataSetChanged();
        count.setText(!ready ? "Loading installed apps…" : cleanup ? (visible.size() + " remaining  ·  ← Uninstall    Keep →") : visible.size() + (visible.size()==1 ? " app" : " apps")
                + (home ? "" : "   ·   " + selected.size() + " queued"));
        empty.setText(ready ? "No matching apps" : "");
        if (home) {
            boolean overview = openedFolder == null && search.getText().toString().trim().isEmpty();
            folders.setVisibility(overview ? View.VISIBLE : View.GONE);
            navigation.setText(overview ? "Organize" : "Back to apps");
            if (overview) {
                list.setVisibility(View.GONE); empty.setVisibility(View.GONE);
                renderFolders();
            } else {
                list.setVisibility(visible.isEmpty() ? View.GONE : View.VISIBLE);
                empty.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);
                if (openedFolder != null && search.length() == 0)
                    count.setText(openedFolder.title + "  ·  " + visible.size() + " apps");
            }
        }
        if (review != null) {
            review.setEnabled(!selected.isEmpty() && pending == null);
            review.setAlpha(review.isEnabled() ? 1f : .52f);
            review.setText(selected.isEmpty() ? "Review uninstall" : "Review uninstall (" + selected.size() + ")");
        }
    }
    private void renderFolders() {
        LinearLayout grid = column();
        if(!grouped) {
            int cols=Math.max(2,Math.min(6,getResources().getConfiguration().screenWidthDp/88));
            LinearLayout appRow=null; int index=0;
            for(InstalledApp app:visible){
                if(index%cols==0){appRow=line();appRow.setGravity(Gravity.TOP);grid.addView(appRow);}
                LinearLayout tile=column();tile.setGravity(Gravity.CENTER_HORIZONTAL);tile.setPadding(dp(3),dp(8),dp(3),dp(8));
                ImageView icon=new ImageView(this); icon.setImageDrawable(app.info.loadIcon(getPackageManager()));
                tile.addView(icon,new LinearLayout.LayoutParams(dp(44),dp(44)));
                TextView caption=label(app.name,13,WHITE,false);caption.setGravity(Gravity.CENTER);caption.setMaxLines(2);caption.setEllipsize(TextUtils.TruncateAt.END);
                tile.addView(caption);tile.setOnClickListener(v->open(app));tile.setOnLongClickListener(v->{rowActions(app);return true;});
                tile.setOnTouchListener(new Swipe(tile,()->app));appRow.addView(tile,weight());index++;
            }
            while(appRow!=null && index%cols!=0){appRow.addView(new View(this),weight());index++;}
            folders.removeAllViews();folders.addView(grid);return;
        }
        int columns = Math.max(1, Math.min(4, (getResources().getConfiguration().screenWidthDp - 32) / 145));
        LinearLayout row = null;
        int index = 0;
        for (AppFolder folder : AppFolder.values()) {
            ArrayList<InstalledApp> members = new ArrayList<>();
            for (InstalledApp a : visible) if (a.folder == folder) members.add(a);
            if (members.isEmpty()) continue;
            if (index % columns == 0) {
                row = line();
                row.setBaselineAligned(false);
                grid.addView(row);
            }
            LinearLayout tile = column();
            tile.setBackground(shape(style.surface, style.shade, 16));
            tile.setPadding(dp(12),dp(14),dp(12),dp(14));
            LinearLayout previews = line();
            for (int i=0; i<Math.min(3, members.size()); i++) {
                InstalledApp app = members.get(i);
                ImageView icon = new ImageView(this);
                Drawable image = icons.get(app.id);
                if (image == null) { image = app.info.loadIcon(getPackageManager()); if (image != null) icons.put(app.id,image); }
                icon.setImageDrawable(image);
                previews.addView(icon, new LinearLayout.LayoutParams(dp(29),dp(29)));
            }
            tile.addView(previews);
            TextView title = label(folder.title,16,WHITE,true);
            title.setPadding(0,dp(9),0,0); tile.addView(title);
            tile.addView(label(members.size() + (members.size()==1 ? " app" : " apps"),13,MUTED,false));
            tile.setFocusable(true); tile.setOnClickListener(v -> { openedFolder = folder; filter(); list.setSelection(0); });
            LinearLayout.LayoutParams size = weight(); size.setMargins(dp(3),dp(3),dp(3),dp(3));
            row.addView(tile,size);
            index++;
        }
        while (row != null && index % columns != 0) { row.addView(new View(this),weight()); index++; }
        folders.removeAllViews(); folders.addView(grid);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (home) resetHomeSearch();
    }
    private boolean canSelect(InstalledApp a) { return !a.locked && !kept.contains(a.id); }
    private void protect(InstalledApp a, boolean on) {
        if (a.locked) { toast("System protection is always on"); return; }
        if (on) { kept.add(a.id); selected.remove(a.id); } else kept.remove(a.id);
        getSharedPreferences("organizer", 0).edit().putStringSet("kept", new HashSet<>(kept)).apply();
        filter(); toast(on ? "Protected " + a.name : "Protection removed");
    }
    private void rowActions(InstalledApp app) {
        String[] items = (home || app.locked) ? new String[]{"App info"} :
                new String[]{kept.contains(app.id) ? "Remove protection" : "Protect app", "App info"};
        new AlertDialog.Builder(this).setTitle(app.name).setItems(items, (d,w) -> {
            if (items[w].equals("App info")) safeStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app.id)));
            else protect(app,!kept.contains(app.id));
        }).show();
    }
    private void open(InstalledApp app) {
        Intent launch = getPackageManager().getLaunchIntentForPackage(app.id);
        if (launch != null) safeStart(launch); else rowActions(app);
    }

    private class AppAdapter extends BaseAdapter {
        public int getCount() { return cleanup ? Math.min(1,visible.size()) : visible.size(); }
        public InstalledApp getItem(int i) { return visible.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int i, View old, ViewGroup parent) {
            Row r = old == null ? new Row() : (Row)old;
            r.bind(getItem(i)); return r;
        }
    }
    private class Row extends LinearLayout {
        private final LinearLayout card, labels;
        private final ImageView icon;
        private final TextView name, meta, status;
        private final CheckBox checkbox;
        private InstalledApp app;

        Row() {
            super(MainActivity.this); setPadding(0,0,0,dp(5));
            card = line(); if(cleanup)card.setMinimumHeight(dp(160)); card.setPadding(dp(12),dp(9),dp(5),dp(9));
            addView(card,new LayoutParams(-1,-2));
            icon = new ImageView(MainActivity.this); card.addView(icon,new LayoutParams(dp(44),dp(44)));
            labels = column(); labels.setPadding(dp(12),0,dp(4),0);
            name = label("",16,WHITE,true); meta = label("",12,MUTED,false); status = label("",12,LILAC,false);
            name.setMaxLines(2); name.setEllipsize(TextUtils.TruncateAt.END);
            labels.addView(name); labels.addView(meta); labels.addView(status); card.addView(labels,weight());
            checkbox = new CheckBox(MainActivity.this);
            checkbox.setButtonTintList(ColorStateList.valueOf(LILAC)); card.addView(checkbox,new LayoutParams(dp(48),dp(48)));
            card.setOnClickListener(v -> open(app)); card.setOnLongClickListener(v -> { rowActions(app); return true; });
            card.setOnTouchListener(new Swipe(card,()->app));
        }
        void bind(InstalledApp value) {
            app=value; card.animate().cancel(); card.setTranslationX(0);
            card.setBackground(shape(selected.contains(app.id)?style.shade:style.surface,style.shade,13));
            Drawable image=icons.get(app.id);
            if (image==null) { image=app.info.loadIcon(getPackageManager()); if(image!=null) icons.put(app.id,image); }
            icon.setImageDrawable(image); name.setText(app.name); meta.setText(app.details);
            status.setText(app.locked ? "System protected" : "Protected");
            status.setVisibility(!home && !canSelect(app) ? VISIBLE : GONE);
            checkbox.setVisibility(!home && !cleanup && canSelect(app) ? VISIBLE : GONE);
            checkbox.setOnCheckedChangeListener(null); checkbox.setChecked(selected.contains(app.id));
            checkbox.setContentDescription("Queue " + app.name);
            checkbox.setOnCheckedChangeListener((v,on) -> {
                if (on && canSelect(app)) selected.add(app.id); else selected.remove(app.id);
                refresh();
            });
        }
    }

    private class Swipe implements View.OnTouchListener {
        private final View card;
        private final java.util.function.Supplier<InstalledApp> source;
        private float downX,downY;
        private boolean swiping;
        Swipe(View card,java.util.function.Supplier<InstalledApp> source){this.card=card;this.source=source;}
        public boolean onTouch(View view, MotionEvent event) {
            InstalledApp app=source.get();
            float dx = event.getRawX()-downX, dy = event.getRawY()-downY;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX=event.getRawX(); downY=event.getRawY(); swiping=false; break;
                case MotionEvent.ACTION_MOVE:
                    if (!swiping && Math.abs(dx)>dp(14) && Math.abs(dx)>1.5f*Math.abs(dy)) {
                        swiping=true; card.cancelLongPress(); card.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (swiping) card.setTranslationX(Math.max(-dp(64),Math.min(dp(64),dx)));
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (swiping) {
                        card.setPressed(false); card.animate().translationX(0).setDuration(140).start();
                        card.getParent().requestDisallowInterceptTouchEvent(false);
                        if (event.getActionMasked()==MotionEvent.ACTION_UP && Math.abs(dx)>=dp(44)) {
                            if (dx>0) protect(app,true);
                            else if (canSelect(app)) swipeRemove(app);
                            else toast("This app is protected");
                        }
                        swiping=false; return true;
                    }
            }
            return swiping;
        }
    }
    private void swipeRemove(InstalledApp app) {
        if(pending!=null || !canSelect(app))return;
        boolean silent=false;
        try{silent=rikka.shizuku.Shizuku.pingBinder() && rikka.shizuku.Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED;}catch(RuntimeException ignored){}
        if(!silent){queue.clear();queue.add(app.id);next();return;}
        final String id=app.id;pending=id;
        new Thread(()->{
            boolean removed=false;
            try {
                PackageInfo current=getPackageManager().getPackageInfo(id,0);
                if(!InstalledApp.systemOrSelf(this,current) && !getSharedPreferences("organizer",0).getStringSet("kept",Collections.emptySet()).contains(id)){
                    java.lang.reflect.Method method=rikka.shizuku.Shizuku.class.getDeclaredMethod("newProcess",String[].class,String[].class,String.class);
                    method.setAccessible(true);
                    java.lang.Process child=(java.lang.Process)method.invoke(null,new String[]{"pm","uninstall","--user",String.valueOf(android.os.Process.myUid()/100000),id},null,null);
                    removed=child.waitFor()==0;
                }
            } catch(Exception ignored){}
            final boolean success=removed;
            runOnUiThread(()->{if(isDestroyed())return;pending=null;
                if(success){selected.remove(id);load();}
                else {queue.clear();queue.add(id);next();}
            });
        }).start();
    }
    private void reviewSelection() {
        if (selected.isEmpty() || pending!=null) return;
        ArrayList<String> ids = new ArrayList<>(), names = new ArrayList<>();
        for (InstalledApp app : apps) if (selected.contains(app.id) && canSelect(app)) { ids.add(app.id); names.add(app.name); }
        if (ids.isEmpty()) return;
        new AlertDialog.Builder(this).setTitle("Uninstall "+ids.size()+" "+(ids.size()==1?"app?":"apps?"))
                .setMessage(TextUtils.join("\n",names)+"\n\nAndroid asks for each removal. Cancel any prompt to stop.")
                .setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,w)->{queue.clear(); queue.addAll(ids); next();}).show();
    }
    private void next() {
        while (!queue.isEmpty()) {
            String id=queue.removeFirst();
            try {
                PackageInfo p=getPackageManager().getPackageInfo(id,0);
                if (InstalledApp.systemOrSelf(this,p) || kept.contains(id)) continue;
                Intent intent=new Intent(Intent.ACTION_UNINSTALL_PACKAGE,Uri.parse("package:"+id));
                intent.putExtra(Intent.EXTRA_RETURN_RESULT,true); pending=id; startActivityForResult(intent,44); return;
            } catch (PackageManager.NameNotFoundException ignored) { selected.remove(id); }
            catch (RuntimeException ex) { queue.clear(); toast("Android could not start the uninstall prompt"); }
        }
        pending=null; load(); refresh();
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==54){
            if(isDefaultHome())toast("AppSort is the default Home");
            else new AlertDialog.Builder(this).setTitle("Choose default Home").setMessage("AppSort was not selected. Open system settings to choose a Home app. Theme packs also work on the OPPO launcher.").setPositiveButton("Open settings",(d,w)->homeSettings()).setNegativeButton("Close",null).show();
            return;
        }
        if (request!=44) return;
        if (result==RESULT_OK) selected.remove(pending); else queue.clear();
        pending=null; next();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putStringArrayList("selected",new ArrayList<>(selected)); state.putStringArrayList("queue",new ArrayList<>(queue));
        if (openedFolder != null) state.putString("folder",openedFolder.name());
        state.putString("pending",pending); state.putString("search",search.getText().toString());
    }
    @Override protected void onResume() { super.onResume(); if(Style.read(this)!=style){recreate();return;}
        mode=studio().getInt("sort",mode);grouped=studio().getBoolean("grouped",grouped);sortLabel.setText(SORTS[mode]);
        kept.clear();kept.addAll(getSharedPreferences("organizer",0).getStringSet("kept",Collections.emptySet()));
        if(pending==null) load(); }
    @Override protected void onDestroy() { ++generation;  unregisterReceiver(packagesChanged); worker.shutdownNow(); super.onDestroy(); }
    void resetHomeSearch() { openedFolder=null; search.setText(""); search.clearFocus(); list.setSelection(0); }
    private int dp(int value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private LinearLayout column() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout line() { LinearLayout l=new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private LinearLayout.LayoutParams weight() { return new LinearLayout.LayoutParams(0,-2,1); }
    private GradientDrawable shape(int a,int b,int r) {
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b}); g.setCornerRadius(dp(r)); return g;
    }
    private TextView label(String text,int sp,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(text); t.setTextSize(sp); t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); return t;
    }
    private TextView action(String s,Runnable run) {
        TextView v=label(s,15,LILAC,true); v.setGravity(Gravity.CENTER); v.setMinHeight(dp(48));
        v.setPadding(dp(10),dp(4),dp(10),dp(4)); v.setFocusable(true); v.setOnClickListener(view->run.run()); return v;
    }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }
}
