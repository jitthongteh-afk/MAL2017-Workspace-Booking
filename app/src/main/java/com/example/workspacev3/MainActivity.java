package com.example.workspacev3;

import android.app.Activity;
import com.example.workspacev3.api.RemoteSession;
import android.app.ProgressDialog;
import com.example.workspacev3.service.BookingServiceException;
import com.example.workspacev3.util.AppExecutors;
import java.util.function.Supplier;
import java.util.function.Consumer;
import android.content.Intent;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Workspace Glass V4: a native Java/XML coursework demonstration.
 * V5.0 SQLite integration and limited coursework API session.
 * SQLite integration generated with assistance from OpenAI ChatGPT.
 */
public final class MainActivity extends Activity {
    private enum Screen { EMP_HOME, AVAILABILITY, ROOM_DETAILS, BOOKING_REVIEW,
        BOOKING_RESULT, MY_BOOKINGS, EMP_HISTORY, BOOKING_DETAILS, MANAGER_HOME,
        MANAGER_CREATE, MANAGER_REQUESTS, REQUEST_DETAILS, MANAGER_BOOKINGS, MANAGER_EDIT, PROFILE, SETTINGS }

    private static final int BLACK = 0xFF050507;
    private static final int SURFACE = 0x0DFFFFFF;
    private static final int SURFACE_ALT = 0xF122242F;
    private static final int BORDER = 0x33FFFFFF;
    private static final int BLUE = 0xFFB4D2E8;
    private static final int WHITE = 0xFFF7F7F7;
    private static final int SECOND = 0xFFC4CAD6;
    private static final int GREEN = 0xFFA5E3BB;
    private static final int AMBER = 0xFFF2CF87;
    private static final int RED = 0xFFF0A2A8;
    private static final int DANGER = 0xFFB83247;
    private static final int GREY = 0xFFC9CDD2;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    private FrameLayout root;
    private LinearLayout toolbar, content;
    private ScrollView scrollArea;
    private View drawerLayer, fixedNavigation;
    private boolean railCollapsed;
    private String editReason="";
    private int scheduleFilter=0;
    private View snackbar;
    private SqliteWorkspaceStore store;
    private boolean databaseBusy;
    private ProgressDialog databaseProgress;
    private Screen screen = Screen.EMP_HOME;
    private Screen bookingDetailsOrigin = Screen.MY_BOOKINGS;
    private boolean remoteMode;
    private String userEmail = "";
    private String userName = "";
    private String selectedRoom = "Meeting Room 2";
    private LocalDate day = LocalDate.now().plusDays(1);
    private LocalTime start = LocalTime.of(10,0);
    private LocalTime end = LocalTime.of(11,0);
    private int roomFilter = 0; // 0 all, 1 meeting, 2 seminar
    private boolean employeeWeek = false, managerWeek = false;
    private boolean managerBookingForEmployee = false;
    private String proxyEmail = BookingStore.DEMO_EMPLOYEE;
    private String proxyName = "Employee Demo";
    private String bookingId = "", requestId = "";
    private boolean cancellationTab = false, requestHistory = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BLACK);
        getWindow().setNavigationBarColor(BLACK);
        getWindow().getDecorView().setSystemUiVisibility(0);
        // The authenticated workspace has a dedicated, explicit layout host.
        remoteMode = getIntent().getBooleanExtra("remote",false);
        userEmail = getIntent().getStringExtra("email");
        userName = getIntent().getStringExtra("name");
        if (userEmail == null || userEmail.isEmpty()) { openLogin(); return; }
        if (userName == null) userName = "Employee";
        screen = homeScreen();
        setContentView(R.layout.activity_workspace);
        root = findViewById(R.id.root);
        AmbientBackground.apply(this);
        toolbar = findViewById(R.id.toolbar);
        content = findViewById(R.id.content);
        scrollArea = findViewById(R.id.scrollArea);
        if (state != null) {
            try { screen = Screen.valueOf(state.getString("screen", homeScreen().name())); } catch (Exception ignored) { screen = homeScreen(); }
            userEmail = state.getString("user", "");
            userName = state.getString("name", "");
            selectedRoom = state.getString("room", selectedRoom);
            try { bookingDetailsOrigin=Screen.valueOf(state.getString("detailsOrigin", "MY_BOOKINGS")); } catch(Exception ignored) {}
            bookingId = state.getString("bookingId", "");
            requestId = state.getString("requestId", "");
            day = LocalDate.parse(state.getString("day", day.toString()));
            start = LocalTime.parse(state.getString("start", start.toString()));
            end = LocalTime.parse(state.getString("end", end.toString()));
            roomFilter = state.getInt("filter", 0);
            employeeWeek = state.getBoolean("empWeek");
            managerWeek = state.getBoolean("mgrWeek");
            cancellationTab = state.getBoolean("cancellationTab");
            requestHistory = state.getBoolean("requestHistory");
            managerBookingForEmployee = state.getBoolean("proxy");
            proxyName = state.getString("proxyName", proxyName);
            proxyEmail = state.getString("proxyEmail", proxyEmail);
            scheduleFilter=state.getInt("scheduleFilter");railCollapsed=state.getBoolean("railCollapsed");editReason=state.getString("editReason", "");
        }
        if (userEmail.isEmpty()) { openLogin(); return; }
        if(remoteMode) {
            RemoteSession session=RemoteSession.current();
            if(session==null||!session.account.email.equalsIgnoreCase(userEmail)){openLogin();return;}
            userName=session.account.name();
            if(state==null){proxyEmail="";proxyName="Select employee";}
        }
        final boolean initialScreen = state == null;
        final String email = userEmail, name = userName;
        runDatabase(() -> new SqliteWorkspaceStore(getApplicationContext(), email, name, remoteMode), loaded -> {
            store = loaded;
            if (initialScreen) screen = homeScreen();
            if (!manager() && screen.name().startsWith("MANAGER_")) screen = homeScreen();
            if (!manager() && screen == Screen.REQUEST_DETAILS) screen = homeScreen();
            if (store.room(selectedRoom) == null && !store.rooms().isEmpty()) selectedRoom = store.rooms().get(0).name;
            render();
        });
    }

    @Override public void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("screen", screen.name()); out.putString("user",userEmail);
        out.putString("name",userName); out.putString("room",selectedRoom);
        out.putString("detailsOrigin",bookingDetailsOrigin.name());
        out.putString("bookingId",bookingId); out.putString("requestId",requestId);
        out.putString("day",day.toString()); out.putString("start",start.toString());
        out.putString("end",end.toString()); out.putInt("filter",roomFilter);
        out.putBoolean("empWeek",employeeWeek); out.putBoolean("mgrWeek",managerWeek);
        out.putBoolean("cancellationTab",cancellationTab); out.putBoolean("requestHistory",requestHistory);
        out.putBoolean("proxy",managerBookingForEmployee);
        out.putInt("scheduleFilter",scheduleFilter);out.putBoolean("railCollapsed",railCollapsed);out.putString("editReason",editReason);
        out.putString("proxyName",proxyName);out.putString("proxyEmail",proxyEmail);
    }

    @Override protected void onResume() {
        super.onResume();
        if(remoteMode && (RemoteSession.current()==null || !RemoteSession.current().account.email.equalsIgnoreCase(userEmail))){openLogin();return;}
        if (store != null && !databaseBusy) refreshDatabase();
    }

    private boolean manager() { return store != null && store.isManager(); }

    private <T> void runDatabase(Supplier<T> operation, Consumer<T> success) {
        if (databaseBusy || isFinishing() || isDestroyed()) return;
        databaseBusy = true;
        databaseProgress = new ProgressDialog(this);
        databaseProgress.setMessage("Loading workspace data...");
        databaseProgress.setCancelable(false);
        databaseProgress.show();
        AppExecutors.database(() -> {
            try {
                T result = operation.get();
                AppExecutors.main(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    finishDatabaseWork();
                    success.accept(result);
                });
            } catch (RuntimeException failure) {
                final String message = failure instanceof BookingServiceException
                        ? failure.getMessage()
                        : "Local database operation could not be verified. Refresh your bookings before retrying.";
                AppExecutors.main(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    finishDatabaseWork();
                    if (store == null) {
                        new AlertDialog.Builder(this).setTitle("Workspace unavailable")
                                .setMessage(message).setPositiveButton("Sign In", (d,w) -> openLogin())
                                .setCancelable(false).show();
                    } else {
                        toast(message);
                    }
                });
            }
        });
    }

    private void finishDatabaseWork() {
        databaseBusy = false;
        if (databaseProgress != null) {
            databaseProgress.dismiss();
            databaseProgress = null;
        }
    }

    private void refreshDatabase() {
        runDatabase(() -> { store.reload(); return true; }, ignored -> render());
    }

    private void mutateDatabase(Runnable operation, Runnable success) {
        runDatabase(() -> { operation.run(); return true; }, ignored -> success.run());
    }

    private void submitDatabase(String owner) {
        final String room = selectedRoom;
        final LocalDate date = day;
        final LocalTime from = start, to = end;
        runDatabase(() -> store.submit(room, owner, date, from, to), id -> {
            bookingId = id;
            go(Screen.BOOKING_RESULT);
        });
    }

    @Override protected void onDestroy() {
        if (databaseProgress != null) { databaseProgress.dismiss(); databaseProgress = null; }
        super.onDestroy();
    }
    private Screen homeScreen() { return manager() ? Screen.MANAGER_HOME : Screen.EMP_HOME; }
    private void go(Screen destination) {
        if(destination==Screen.BOOKING_RESULT){
            screen=manager()?Screen.MANAGER_BOOKINGS:Screen.MY_BOOKINGS;render();
            Intent intent=new Intent(this,BookingResultActivity.class);
            intent.putExtra("bookingId",bookingId);intent.putExtra("email",userEmail);intent.putExtra("remote",remoteMode);
            startActivityForResult(intent,91);return;
        }
        screen=destination;render();
        content.animate().cancel();content.setAlpha(0.65f);content.setTranslationY(dp(6));
        content.animate().alpha(1f).translationY(0f).setDuration(160).start();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==91 && store!=null){go(result==RESULT_FIRST_USER?homeScreen():(manager()?Screen.MANAGER_BOOKINGS:Screen.MY_BOOKINGS));}
    }
    private int dp(float n) { return (int)(n*getResources().getDisplayMetrics().density + .5f); }

    private GradientDrawable bg(int fill, int radius, int border) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill); d.setCornerRadius(dp(radius));
        if (border != 0) d.setStroke(dp(1),border);
        return d;
    }
    private LinearLayout vertical() {
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;
    }
    private LinearLayout horizontal() {
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    private LinearLayout.LayoutParams lp(int w,int h) {
        return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));
    }
    private TextView text(String value,int sp,int color,boolean bold) {
        TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL);return t;
    }
    private void pad(View v,int h,int vSpace) { v.setPadding(dp(h),dp(vSpace),dp(h),dp(vSpace)); }
    private void add(LinearLayout parent,View child,int bottom) {
        LinearLayout.LayoutParams p=lp(-1,-2);p.bottomMargin=dp(bottom);parent.addView(child,p);
    }
    private View space(int height) { View v=new View(this);v.setMinimumHeight(dp(height));return v; }
    private void heading(String label) { add(content,text(label,24,WHITE,true),20); }
    private void section(LinearLayout parent,String label) { add(parent,text(label,16,WHITE,true),12); }
    private LinearLayout card() {
        LinearLayout c=vertical();c.setBackground(bg(SURFACE,10,BORDER));c.setElevation(dp(2));pad(c,14,13);return c;
    }
    private TextView button(String title,boolean primary,Runnable click) {
        TextView b=text(title,15,primary?0xFF080B0D:WHITE,true);
        b.setGravity(Gravity.CENTER);b.setMinHeight(dp(50));b.setElevation(dp(primary?1:0));
        b.setBackground(bg(primary?BLUE:SURFACE,10,primary?0:BORDER));
        b.setOnClickListener(v->{v.setEnabled(false);try{click.run();}finally{v.postDelayed(()->v.setEnabled(true),280);}});GlassMotion.bind(b);return b;
    }
    private TextView dangerButton(String title,Runnable click) {
        TextView b=button(title,false,click);b.setTextColor(RED);b.setBackground(bg(SURFACE,9,RED));return b;
    }
    private TextView link(String title,Runnable click) {
        TextView l=text(title,14,BLUE,true);l.setGravity(Gravity.CENTER_VERTICAL);
        l.setMinHeight(dp(48));l.setOnClickListener(v->click.run());GlassMotion.bind(l);return l;
    }
    private TextView smallTag(String title,int color) {
        TextView tag=text(title,12,color,true);
        tag.setBackground(bg(SURFACE_ALT,7,0));pad(tag,8,5);return tag;
    }
    private TextView cell(String title,int color,int width) {
        TextView t=text(title,12,color,false);t.setGravity(Gravity.CENTER);
        t.setBackground(bg(SURFACE,5,BORDER));
        t.setMinHeight(dp(42)); t.setMinWidth(dp(width));return t;
    }
    private View stripe(int color,int height) {
        View v=new View(this);v.setBackground(bg(color,3,0));
        v.setLayoutParams(lp(4,height));return v;
    }
    private void divider(LinearLayout parent,int bottom) {
        View v=new View(this);v.setBackgroundColor(BORDER);
        LinearLayout.LayoutParams p=lp(-1,1);p.topMargin=dp(6);p.bottomMargin=dp(bottom);parent.addView(v,p);
    }
    private void detailsRow(LinearLayout parent,String k,String v) {
        LinearLayout line=horizontal();TextView label=text(k,14,SECOND,false);
        line.addView(label,new LinearLayout.LayoutParams(0,dp(29),1));
        TextView value=text(v,14,WHITE,true);value.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        line.addView(value,lp(-2,-2));add(parent,line,7);
    }
    private String nice(LocalDate date) {return date.format(DATE);}
    private String interval(LocalTime s,LocalTime e){return s.format(CLOCK)+"–"+e.format(CLOCK);}
    private String interval(BookingStore.Booking b){return interval(b.start,b.end);}
    private void toast(String message) {
        if(root==null){Toast.makeText(this,message,Toast.LENGTH_SHORT).show();return;}
        if(snackbar!=null)root.removeView(snackbar);
        TextView bar=text(message,14,WHITE,true);pad(bar,16,14);bar.setBackground(bg(0xFF272A35,8,BORDER));bar.setElevation(dp(9));
        FrameLayout.LayoutParams params=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);params.setMargins(dp(16),0,dp(16),dp(16));
        root.addView(bar,params);snackbar=bar;bar.setOnClickListener(v->root.removeView(bar));bar.postDelayed(()->{root.removeView(bar);if(snackbar==bar)snackbar=null;},3500);
    }

    private void confirm(String title,String message,String yes,Runnable action) {
        boolean dangerous=title.toLowerCase(Locale.ROOT).startsWith("cancel booking")||title.toLowerCase(Locale.ROOT).startsWith("request cancellation")||title.toLowerCase(Locale.ROOT).startsWith("approve cancellation")||title.toLowerCase(Locale.ROOT).startsWith("reject");
        DialogPanel panel=new DialogPanel(this,title,false);
        add(panel.body,text(message,15,SECOND,false),18);
        LinearLayout buttons=horizontal();TextView back=button("Back",false,panel::dismiss);TextView ok=button(yes,true,()->{panel.dismiss();action.run();});
        if(dangerous){ok.setBackground(bg(DANGER,8,0));ok.setTextColor(WHITE);}
        twoFields(panel.body,back,ok);panel.show();
    }

    private void choose(String title,String[] options,java.util.function.IntConsumer selection) {
        DialogPanel panel=new DialogPanel(this,title,true);
        for(int i=0;i<options.length;i++){final int index=i;add(panel.body,button(options[i],false,()->{panel.dismiss();selection.accept(index);}),6);}
        panel.show();
    }

    private ImageView image(int id,int color,int width) {
        ImageView iv=new ImageView(this);iv.setImageResource(id);iv.setColorFilter(color);
        iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        iv.setPadding(dp(9),dp(8),dp(9),dp(8));
        iv.setLayoutParams(lp(width,44));return iv;
    }
    private void render() {
        if (store == null) return;
        toolbar.removeAllViews();content.removeAllViews();closeDrawer();
        int widthDp=getResources().getConfiguration().screenWidthDp;
        int contentWidth = -1;
        updateWideNavigation();
        // A ScrollView contains a full-width FrameLayout, with a centered child.
        // No runtime translation or weighted zero-height root is used.
        FrameLayout.LayoutParams cp = (FrameLayout.LayoutParams) content.getLayoutParams();
        cp.width = contentWidth < 0 ? ViewGroup.LayoutParams.MATCH_PARENT : dp(contentWidth);
        cp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        content.setLayoutParams(cp);
        drawToolbar();
        switch (screen) {
            case EMP_HOME: showEmployeeHome();break;
            case AVAILABILITY: showAvailability();break;
            case ROOM_DETAILS: showRoomDetails();break;
            case BOOKING_REVIEW: showBookingReview();break;
            case BOOKING_RESULT: go(Screen.BOOKING_RESULT);return;
            case MY_BOOKINGS: showMyBookings(false);break;
            case EMP_HISTORY: showMyBookings(true);break;
            case BOOKING_DETAILS: showBookingDetails();break;
            case MANAGER_HOME: showManagerHome();break;
            case MANAGER_CREATE: showManagerCreate();break;
            case MANAGER_REQUESTS: showRequests();break;
            case REQUEST_DETAILS: showRequestDetails();break;
            case MANAGER_BOOKINGS: showManagerBookings();break;
            case SETTINGS: showSettings();break;
            case PROFILE: showProfile();break;
            case MANAGER_EDIT: showManagerEdit();break;
        }
        scrollArea.post(()->{
            scrollArea.scrollTo(0,0);
            android.util.Log.i("WorkspaceV4", "screen=" + screen + " scroll=" + scrollArea.getWidth() + "x" + scrollArea.getHeight()
                    + " content=" + content.getWidth() + "x" + content.getHeight() + " children=" + content.getChildCount());
        });
    }
    private boolean isRoot() {return screen==Screen.EMP_HOME||screen==Screen.MANAGER_HOME;}
    private void drawToolbar() {
        ImageView left=image(isRoot()?R.drawable.ic_menu:R.drawable.ic_back,WHITE,48);
        left.setContentDescription(isRoot()?"Open navigation menu":"Back");
        left.setOnClickListener(v->{if(isRoot()){if(wide()){railCollapsed=!railCollapsed;render();}else openDrawer();}else navigateBack();});
        toolbar.addView(left);
        TextView brand=text("WORKSPACE",16,BLUE,true);brand.setGravity(Gravity.CENTER);
        toolbar.addView(brand,new LinearLayout.LayoutParams(0,-1,1));
        ImageView profile=image(R.drawable.ic_profile,WHITE,48);
        profile.setContentDescription("Profile and settings");profile.setOnClickListener(v->go(Screen.PROFILE));
        toolbar.addView(profile);
    }
    private void navigateBack() {
        switch(screen) {
            case AVAILABILITY:go(Screen.EMP_HOME);break;
            case ROOM_DETAILS:go(Screen.AVAILABILITY);break;
            case BOOKING_REVIEW:go(Screen.ROOM_DETAILS);break;
            case BOOKING_RESULT:go(manager()?Screen.MANAGER_BOOKINGS:Screen.MY_BOOKINGS);break;
            case BOOKING_DETAILS:go(bookingDetailsOrigin);break;
            case REQUEST_DETAILS:go(Screen.MANAGER_REQUESTS);break;
            case EMP_HISTORY:go(Screen.MY_BOOKINGS);break;
            case MANAGER_CREATE:case MANAGER_REQUESTS:case MANAGER_BOOKINGS:go(Screen.MANAGER_HOME);break;
            case SETTINGS:case PROFILE:go(homeScreen());break;
            case MANAGER_EDIT:go(Screen.BOOKING_DETAILS);break;
            default:go(homeScreen());break;
        }
    }
    @Override public void onBackPressed(){if(databaseBusy)return;if(drawerLayer!=null)closeDrawer();else if(isRoot())confirm("Sign out?","Return to the sign-in screen?","Sign Out",this::logout);else navigateBack();}
    private void logout(){userEmail="";userName="";openLogin();}
    private void openLogin(){RemoteSession.clear();startActivity(new Intent(this, LoginActivity.class));finish();}

    private void closeDrawer(){if(drawerLayer!=null){root.removeView(drawerLayer);drawerLayer=null;}}
    private void openDrawer(){
        if(drawerLayer!=null)return;
        FrameLayout overlay=new FrameLayout(this);overlay.setBackgroundColor(0xB8000000);overlay.setOnClickListener(v->closeDrawer());
        int width=Math.min((int)(getResources().getDisplayMetrics().widthPixels*.84f),dp(340));ScrollView panel=navPanel(false,true);overlay.addView(panel,new FrameLayout.LayoutParams(width,-1,Gravity.START));root.addView(overlay,new FrameLayout.LayoutParams(-1,-1));drawerLayer=overlay;panel.setTranslationX(-width);panel.animate().translationX(0).setDuration(180).start();
    }
    private boolean wide(){return getResources().getConfiguration().screenWidthDp>=600||getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;}
    private void updateWideNavigation(){
        if(fixedNavigation!=null){root.removeView(fixedNavigation);fixedNavigation=null;}
        int width=wide()?dp(railCollapsed?60:getResources().getConfiguration().screenWidthDp<840?205:260):0;
        FrameLayout.LayoutParams scroll=(FrameLayout.LayoutParams)scrollArea.getLayoutParams();scroll.leftMargin=width;scrollArea.setLayoutParams(scroll);
        FrameLayout.LayoutParams bar=(FrameLayout.LayoutParams)toolbar.getLayoutParams();bar.leftMargin=width;toolbar.setLayoutParams(bar);
        if(wide()){fixedNavigation=navPanel(railCollapsed,false);root.addView(fixedNavigation,new FrameLayout.LayoutParams(width,-1,Gravity.START));}
    }
    private ScrollView navPanel(boolean collapsed,boolean overlay){
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);LinearLayout panel=vertical();panel.setBackground(bg(0xF2181A23,0,BORDER));pad(panel,collapsed?5:14,16);panel.setOnClickListener(v->{});sc.addView(panel,new ScrollView.LayoutParams(-1,-2));
        LinearLayout head=horizontal();ImageView logo=image(R.drawable.ic_building,BLUE,40);if(!collapsed)head.addView(logo);if(!collapsed){head.addView(text("Workspace",16,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));}TextView close=link(overlay?"×":collapsed?"›":"‹",()->{if(overlay)closeDrawer();else{railCollapsed=!railCollapsed;render();}});close.setGravity(Gravity.CENTER);head.addView(close,new LinearLayout.LayoutParams(dp(44),dp(48)));add(panel,head,12);divider(panel,8);
        if(!collapsed){add(panel,text(userName,17,WHITE,true),3);add(panel,text(manager()?"Manager":"Employee",13,SECOND,false),12);divider(panel,7);add(panel,text(manager()?"MANAGEMENT":"WORKSPACE",11,SECOND,true),6);}
        if(manager()){
            navItem(panel,"Room Schedule",R.drawable.ic_nav_schedule,()->go(Screen.MANAGER_HOME),screen==Screen.MANAGER_HOME,collapsed,0);
            navItem(panel,"Create Booking",R.drawable.ic_nav_create,()->go(Screen.MANAGER_CREATE),screen==Screen.MANAGER_CREATE,collapsed,0);
            navItem(panel,"Requests",R.drawable.ic_nav_requests,()->{requestHistory=false;go(Screen.MANAGER_REQUESTS);},screen==Screen.MANAGER_REQUESTS&&!requestHistory,collapsed,pendingCount(null));
            navItem(panel,"Manage Bookings",R.drawable.ic_nav_manage,()->go(Screen.MANAGER_BOOKINGS),screen==Screen.MANAGER_BOOKINGS,collapsed,0);
            navItem(panel,"History",R.drawable.ic_nav_history,()->{requestHistory=true;go(Screen.MANAGER_REQUESTS);},screen==Screen.MANAGER_REQUESTS&&requestHistory,collapsed,0);
        }else{
            navItem(panel,"Home",R.drawable.ic_nav_home,()->go(Screen.EMP_HOME),screen==Screen.EMP_HOME,collapsed,0);
            navItem(panel,"Find Rooms",R.drawable.ic_nav_rooms,()->go(Screen.AVAILABILITY),screen==Screen.AVAILABILITY,collapsed,0);
            navItem(panel,"My Bookings",R.drawable.ic_nav_bookings,()->go(Screen.MY_BOOKINGS),screen==Screen.MY_BOOKINGS,collapsed,0);
            navItem(panel,"History",R.drawable.ic_nav_history,()->go(Screen.EMP_HISTORY),screen==Screen.EMP_HISTORY,collapsed,0);
        }
        divider(panel,8);if(!collapsed)add(panel,text("ACCOUNT",11,SECOND,true),6);
        navItem(panel,"Profile",R.drawable.ic_profile,()->go(Screen.PROFILE),screen==Screen.PROFILE,collapsed,0);navItem(panel,"Settings",R.drawable.ic_nav_settings,()->go(Screen.SETTINGS),screen==Screen.SETTINGS,collapsed,0);
        View spacer=new View(this);panel.addView(spacer,new LinearLayout.LayoutParams(-1,0,1));divider(panel,8);
        navItem(panel,"Sign Out",R.drawable.ic_nav_logout,()->confirm("Sign out?","Return to Sign In?","Sign Out",this::logout),false,collapsed,0);if(!collapsed)add(panel,text("Version 5.0",11,SECOND,false),0);return sc;
    }
    private void navItem(LinearLayout panel,String name,int icon,Runnable action,boolean active,boolean collapsed,int count){
        LinearLayout row=horizontal();row.setContentDescription(name+(count>0?" "+count:""));row.setMinimumHeight(dp(48));if(active)row.setBackground(bg(0xFF283743,7,0));int color=name.equals("Sign Out")?RED:active?BLUE:WHITE;row.addView(image(icon,color,42));if(!collapsed){row.addView(text(name,14,color,active),new LinearLayout.LayoutParams(0,-2,1));if(count>0)row.addView(text(String.valueOf(count),12,AMBER,true));}row.setOnClickListener(v->{closeDrawer();action.run();});add(panel,row,3);
    }

    private int drawerIcon(String title) {
        switch (title) {
            case "Home": return R.drawable.ic_nav_home;
            case "Find Rooms": return R.drawable.ic_nav_rooms;
            case "My Bookings": return R.drawable.ic_nav_bookings;
            case "History": return R.drawable.ic_nav_history;
            case "Week Schedule": return R.drawable.ic_nav_schedule;
            case "Create Booking": return R.drawable.ic_nav_create;
            case "Requests": return R.drawable.ic_nav_requests;
            case "Manage Bookings": return R.drawable.ic_nav_manage;
            case "Settings": return R.drawable.ic_nav_settings;
            default: return R.drawable.ic_nav_logout;
        }
    }
    private void drawerEntry(LinearLayout parent,String title,Runnable click,boolean selected){
        LinearLayout line=horizontal();line.setMinimumHeight(dp(50));
        ImageView icon=image(drawerIcon(title),selected?BLUE:GREY,40);
        line.addView(icon);
        TextView t=text(title,15,selected?BLUE:WHITE,selected);
        LinearLayout.LayoutParams p=lp(-2,-2);p.leftMargin=dp(6);line.addView(t,p);
        if(selected)line.setBackground(bg(0xFF283743,9,0));
        line.setOnClickListener(v->{closeDrawer();click.run();}); add(parent,line,3);
    }

    private void datePicker(){
        boolean historical=manager()&&(screen==Screen.MANAGER_HOME||screen==Screen.MANAGER_BOOKINGS);
        DialogPanel panel=new DialogPanel(this,"Select Date",true);
        LocalDate[] selected={day}, month={day.withDayOfMonth(1)};
        Runnable[] draw=new Runnable[1];
        draw[0]=()->{panel.body.removeAllViews();LinearLayout nav=horizontal();nav.addView(button("‹",false,()->{month[0]=month[0].minusMonths(1);draw[0].run();}),lp(48,48));TextView label=text(month[0].format(DateTimeFormatter.ofPattern("MMMM yyyy",Locale.ENGLISH)),16,WHITE,true);label.setGravity(Gravity.CENTER);nav.addView(label,new LinearLayout.LayoutParams(0,dp(48),1));nav.addView(button("›",false,()->{month[0]=month[0].plusMonths(1);draw[0].run();}),lp(48,48));add(panel.body,nav,10);
            twoFields(panel.body,button("Today",false,()->{selected[0]=LocalDate.now();month[0]=selected[0].withDayOfMonth(1);draw[0].run();}),button("Tomorrow",false,()->{selected[0]=LocalDate.now().plusDays(1);month[0]=selected[0].withDayOfMonth(1);draw[0].run();}));
            LinearLayout weekdays=horizontal();for(String n:new String[]{"M","T","W","T","F","S","S"}){TextView t=text(n,12,SECOND,true);t.setGravity(Gravity.CENTER);weekdays.addView(t,new LinearLayout.LayoutParams(0,dp(32),1));}add(panel.body,weekdays,2);
            LocalDate first=month[0];int offset=first.getDayOfWeek().getValue()-1;for(int row=0;row<6;row++){LinearLayout line=horizontal();for(int col=0;col<7;col++){int n=row*7+col-offset+1;if(n<1||n>first.lengthOfMonth()){line.addView(new View(this),new LinearLayout.LayoutParams(0,dp(48),1));continue;}LocalDate date=first.withDayOfMonth(n);TextView cell=button(String.valueOf(n),date.equals(selected[0]),()->{selected[0]=date;draw[0].run();});if(!historical&&date.isBefore(LocalDate.now())){cell.setEnabled(false);cell.setAlpha(.32f);}line.addView(cell,new LinearLayout.LayoutParams(0,dp(48),1));}add(panel.body,line,2);}
            add(panel.body,button("Apply · "+selected[0].format(SHORT_DATE),true,()->{if(!historical&&selected[0].isBefore(LocalDate.now()))return;day=selected[0];panel.dismiss();render();}),0);
        };draw[0].run();panel.show();
    }

    private void editTimeRange(){
        choose("Edit Time",new String[]{"Start time  ·  "+start.format(CLOCK),"End time  ·  "+end.format(CLOCK)},
                i->timePicker(i==0));
    }
    private long durationMinutes(){return Math.max(30,Duration.between(start,end).toMinutes());}
    private String durationLabel(long minutes){long h=minutes/60,m=minutes%60;return h==0?m+" min":h+" h"+(m==0?"":" "+m+" min");}
    private void durationPicker(){
        DialogPanel panel=new DialogPanel(this,"Duration",true);long[] chosen={durationMinutes()};
        TextView value=text(durationLabel(chosen[0]),24,WHITE,true);value.setGravity(Gravity.CENTER);LinearLayout line=horizontal();
        line.addView(button("−",false,()->{chosen[0]=Math.max(30,chosen[0]-30);value.setText(durationLabel(chosen[0]));}),lp(56,50));line.addView(value,new LinearLayout.LayoutParams(0,dp(56),1));line.addView(button("+",false,()->{chosen[0]=Math.min(600,chosen[0]+30);value.setText(durationLabel(chosen[0]));}),lp(56,50));add(panel.body,line,10);
        add(panel.body,button("Choose duration",false,()->{String[] labels=new String[20];for(int i=0;i<20;i++)labels[i]=durationLabel((i+1)*30);choose("Duration",labels,i->{chosen[0]=(i+1)*30;value.setText(durationLabel(chosen[0]));});}),10);
        add(panel.body,button("Apply",true,()->{LocalTime latest=BookingRules.CLOSE.minusMinutes(chosen[0]);if(start.isAfter(latest))start=latest;end=start.plusMinutes(chosen[0]);panel.dismiss();render();}),0);panel.show();
    }

    private void timePicker(boolean chooseStart){
        List<LocalTime> times=new ArrayList<>();LocalTime cursor=chooseStart?BookingRules.OPEN:start.plusMinutes(30);
        LocalTime limit=chooseStart?BookingRules.CLOSE.minusMinutes(durationMinutes()):BookingRules.CLOSE;
        while(!cursor.isAfter(limit)){times.add(cursor);cursor=cursor.plusMinutes(30);}if(times.isEmpty()){toast("Choose a shorter duration or earlier start time.");return;}
        String[] labels=new String[times.size()];for(int i=0;i<labels.length;i++)labels[i]=times.get(i).format(CLOCK);
        DialogPanel panel=new DialogPanel(this,chooseStart?"Start Time":"End Time",true);
        android.widget.NumberPicker picker=new android.widget.NumberPicker(this);picker.setMinValue(0);picker.setMaxValue(labels.length-1);picker.setDisplayedValues(labels);picker.setWrapSelectorWheel(false);picker.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);picker.setValue(Math.max(0,times.indexOf(chooseStart?start:end)));add(panel.body,picker,14);
        add(panel.body,button("Apply",true,()->{if(chooseStart){long minutes=durationMinutes();start=times.get(picker.getValue());end=start.plusMinutes(minutes);}else end=times.get(picker.getValue());panel.dismiss();render();}),0);panel.show();
    }

    private LinearLayout valueField(String label,String value,Runnable action){
        LinearLayout wrapper=card();
        add(wrapper,text(label,12,SECOND,false),3);
        TextView v=text(value+"  ⌄",15,WHITE,true);add(wrapper,v,0);
        wrapper.setMinimumHeight(dp(66));wrapper.setOnClickListener(x->action.run());GlassMotion.bind(wrapper);
        return wrapper;
    }
    private void twoFields(LinearLayout parent,View a,View b){
        LinearLayout line=horizontal();
        LinearLayout.LayoutParams half=new LinearLayout.LayoutParams(0,-2,1);
        half.rightMargin=dp(8);line.addView(a,half);
        line.addView(b,new LinearLayout.LayoutParams(0,-2,1));add(parent,line,10);
    }
    private String filterName(){return roomFilter==1?"Meeting Rooms":roomFilter==2?"Seminar Rooms":"All Rooms";}
    private void pickFilter(){choose("Room Type",new String[]{"All Rooms","Meeting Rooms","Seminar Rooms"},i->{roomFilter=i;render();});}
    private boolean matches(BookingStore.Room r){return roomFilter==0||(roomFilter==1&&!r.seminar())||(roomFilter==2&&r.seminar());}
    private int availabilityCount(LocalDate date,LocalTime s,LocalTime e){
        if(!BookingRules.validTimes(s,e)||!BookingRules.futureSlot(date,s,LocalDateTime.now())||!store.ownerFree(userEmail,date,s,e))return 0;
        int count=0;for(BookingStore.Room room:store.rooms())if(matches(room)&&store.isFree(room.name,date,s,e))count++;
        return count;
    }
    private int statusColor(String status) {
        if("CONFIRMED".equals(status)||"Available".equals(status))return GREEN;
        if("PENDING".equals(status)||"Cancellation Pending".equals(status)||"Held".equals(status))return AMBER;
        if("BOOKED".equals(status)||"REJECTED".equals(status)||"Conflict".equals(status))return RED;
        return GREY;
    }
    private String shownStatus(BookingStore.Booking b){
        if ("CONFIRMED".equals(b.status)&&store.pendingRequestFor(b.id,"CANCELLATION")!=null)
            return "Cancellation Pending";
        switch(b.status){case "CONFIRMED":return "Confirmed";case "PENDING":return "Pending Approval";
            case "REJECTED":return "Rejected";case "WITHDRAWN":return "Withdrawn";
            case "EXPIRED":return "Expired";case "CANCELLED":return "Cancelled";
            default:return b.status;}
    }
    private int shownColor(BookingStore.Booking b){
        String state=shownStatus(b);
        if("Confirmed".equals(state))return GREEN;
        if(state.startsWith("Pending")||state.equals("Cancellation Pending"))return AMBER;
        if(state.equals("Rejected"))return RED;
        return GREY;
    }

    private void showEmployeeHome(){
        heading("Find a room");
        LinearLayout search=card();
        twoFields(search,valueField("Date",day.format(SHORT_DATE),this::datePicker),valueField("Duration",durationLabel(durationMinutes()),this::durationPicker));
        twoFields(search,valueField("Start Time",start.format(CLOCK),()->timePicker(true)),valueField("End Time",end.format(CLOCK),()->timePicker(false)));
        LinearLayout row=horizontal();LinearLayout.LayoutParams typeParams=new LinearLayout.LayoutParams(0,-2,1);typeParams.rightMargin=dp(8);
        row.addView(valueField("Room Type",filterName(),this::pickFilter),typeParams);
        TextView find=button("Find Rooms",true,()->{
            if(!store.canBook(day,start,end)){toast(store.validationError(day,start,end));return;}
            if(!store.ownerFree(userEmail,day,start,end)){toast("You already have a booking at this time. Choose another time.");return;}
            go(Screen.AVAILABILITY);
        });
        row.addView(find,new LinearLayout.LayoutParams(0,dp(67),1));add(search,row,0);add(content,search,22);
        section(content,"Next Booking");
        BookingStore.Booking next=store.nextBooking(userEmail,LocalDateTime.now());
        if(next==null)add(content,text("No upcoming bookings",14,SECOND,false),12);
        else add(content,bookingListRow(next),10);
        add(content,button("View My Bookings",false,()->go(Screen.MY_BOOKINGS)),0);
    }

    private void toggle(LinearLayout parent,String left,String right,boolean rightSelected,
                        Runnable leftClick,Runnable rightClick){
        LinearLayout line=horizontal();line.setBackground(bg(SURFACE,10,BORDER));pad(line,3,3);
        TextView a=text(left,14,!rightSelected?BLUE:SECOND,!rightSelected);a.setGravity(Gravity.CENTER);
        TextView b=text(right,14,rightSelected?BLUE:SECOND,rightSelected);b.setGravity(Gravity.CENTER);
        a.setMinHeight(dp(48));b.setMinHeight(dp(48));
        if(!rightSelected)a.setBackground(bg(0xFF283743,8,0));
        if(rightSelected)b.setBackground(bg(0xFF283743,8,0));
        line.addView(a,new LinearLayout.LayoutParams(0,-2,1));line.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        a.setOnClickListener(v->leftClick.run());b.setOnClickListener(v->rightClick.run());
        add(parent,line,14);
    }

    private void showAvailability(){
        heading("Available Rooms");
        LinearLayout summary=card();
        detailsRow(summary,"Date",day.format(SHORT_DATE));
        detailsRow(summary,"Time",interval(start,end));
        detailsRow(summary,"Duration",durationLabel(durationMinutes()));
        detailsRow(summary,"Room Type",filterName());
        TextView edit=link("Edit Search",()->go(Screen.EMP_HOME));summary.addView(edit);
        add(content,summary,16);
        toggle(content,"Day","Week",employeeWeek,
                ()->{employeeWeek=false;render();},()->{employeeWeek=true;render();});
        section(content,employeeWeek?"Available dates":"Available time slots");
        if(employeeWeek) employeeWeekStrip(); else employeeDayStrip();
        divider(content,14);
        section(content,"Available for selected time");
        int count=0;
        for(BookingStore.Room room:store.rooms()){
            if(!BookingRules.validTimes(start,end)||!matches(room)||!store.isFree(room.name,day,start,end)
                    ||!BookingRules.futureSlot(day,start,LocalDateTime.now())||!store.ownerFree(userEmail,day,start,end)) continue;
            count++;
            add(content,roomCard(room),9);
        }
        if(count==0){
            LinearLayout empty=card();add(empty,text(store.ownerFree(userEmail,day,start,end)?"No rooms available":"You already have a booking at this time.",16,WHITE,true),8);
            add(empty,button("Change Time",false,()->timePicker(true)),0);
            add(content,empty,0);
        }
    }
    private void employeeDayStrip(){
        HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row=horizontal();long duration=Math.max(30,Duration.between(start,end).toMinutes());
        for(LocalTime tick=BookingRules.OPEN;Duration.between(tick,BookingRules.CLOSE).toMinutes()>=duration;tick=tick.plusMinutes(30)){
            final LocalTime time=tick;LocalTime fin=tick.plusMinutes(duration);
            int available=availabilityCount(day,time,fin);boolean active=time.equals(start);
            LinearLayout tile=vertical();tile.setBackground(bg(active?0xFF283743:SURFACE,9,active?BLUE:0));
            pad(tile,11,9);
            TextView label=text(time.format(CLOCK),14,active?BLUE:WHITE,active);
            label.setGravity(Gravity.CENTER);add(tile,label,5);
            TextView qty=text(available+" free",12,available>0?GREEN:SECOND,false);qty.setGravity(Gravity.CENTER);
            tile.addView(qty);
            LinearLayout.LayoutParams p=lp(100,-2);p.rightMargin=dp(8);row.addView(tile,p);
            tile.setOnClickListener(v->{start=time;end=fin;render();});
        }
        scroll.addView(row);add(content,scroll,14);
    }
    private void employeeWeekStrip(){
        HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row=horizontal();LocalDate monday=day.with(DayOfWeek.MONDAY);
        for(int i=0;i<7;i++){
            LocalDate d=monday.plusDays(i);int available=availabilityCount(d,start,end);
            boolean active=d.equals(day);
            LinearLayout tile=vertical();tile.setBackground(bg(active?0xFF283743:SURFACE,9,active?BLUE:0));pad(tile,10,8);
            TextView top=text(d.getDayOfWeek().toString().substring(0,3),12,SECOND,false);top.setGravity(Gravity.CENTER);
            add(tile,top,2);
            TextView dateText=text(String.valueOf(d.getDayOfMonth()),17,active?BLUE:WHITE,true);dateText.setGravity(Gravity.CENTER);
            add(tile,dateText,4);
            TextView count=text(available+" free",12,available>0?GREEN:SECOND,false);count.setGravity(Gravity.CENTER);
            tile.addView(count);
            LinearLayout.LayoutParams p=lp(78,-2);p.rightMargin=dp(7);row.addView(tile,p);
            tile.setOnClickListener(v->{day=d;render();});
        }
        scroll.addView(row);add(content,scroll,14);
    }
    private int roomPhoto(String name){
        int[] images={R.drawable.room_1,R.drawable.room_2,R.drawable.room_3,R.drawable.room_4,R.drawable.room_5,R.drawable.room_6,R.drawable.room_7};
        for(int i=0;i<BookingStore.ROOMS.size();i++)if(BookingStore.ROOMS.get(i).name.equals(name))return images[i];return images[0];
    }
    private ImageView photo(String room){
        ImageView photo=new ImageView(this);photo.setImageResource(roomPhoto(room));photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setContentDescription("Illustrative photo of "+room);photo.setBackground(bg(SURFACE_ALT,7,0));photo.setClipToOutline(true);return photo;
    }
    private View roomCard(BookingStore.Room room){
        boolean special=BookingRules.isSpecial(room.name,start,end);Runnable open=()->{selectedRoom=room.name;go(Screen.ROOM_DETAILS);};
        LinearLayout outer=horizontal();outer.setBackground(bg(SURFACE,10,BORDER));pad(outer,8,10);
        outer.addView(photo(room.name),lp(78,100));LinearLayout info=vertical();pad(info,8,2);
        add(info,text(room.name,15,WHITE,true),4);add(info,text(room.capacity+" people",12,SECOND,false),4);add(info,text(day.format(SHORT_DATE)+" · "+interval(start,end),12,WHITE,false),4);add(info,text(special?"Approval Required":"Instant Booking",12,special?AMBER:GREEN,true),0);
        outer.addView(info,new LinearLayout.LayoutParams(0,-2,1));TextView action=button("Book",false,open);action.setTextColor(BLUE);action.setBackground(bg(SURFACE,7,BLUE));outer.addView(action,lp(66,48));outer.setOnClickListener(v->open.run());return outer;
    }

    private void showRoomDetails(){
        BookingStore.Room room=store.room(selectedRoom);if(room==null){go(Screen.AVAILABILITY);return;}
        heading(room.name);ImageView picture=photo(room.name);LinearLayout.LayoutParams pictureParams=lp(-1,220);pictureParams.bottomMargin=dp(14);content.addView(picture,pictureParams);
        LinearLayout c=card();detailsRow(c,"Capacity",room.capacity+" people");add(c,text(room.seminar()?"Wi-Fi · Projector · Whiteboard":"Wi-Fi · Display · Whiteboard",13,SECOND,false),10);detailsRow(c,"Date",day.format(SHORT_DATE));detailsRow(c,"Time",interval(start,end));detailsRow(c,"Duration",durationLabel(durationMinutes()));boolean special=BookingRules.isSpecial(room.name,start,end);add(c,text(special?"Approval Required":"Instant Booking",14,special?AMBER:GREEN,true),0);add(content,c,14);
        section(content,"Room Availability");add(content,valueField("Date",day.format(SHORT_DATE),this::datePicker),8);
        for(int i=0;i<20;i+=4){LinearLayout line=horizontal();for(int j=0;j<4;j++){LocalTime t=BookingRules.OPEN.plusMinutes((i+j)*30L);boolean free=store.isFree(room.name,day,t,t.plusMinutes(30))&&store.ownerFree(userEmail,day,t,t.plusMinutes(30))&&BookingRules.futureSlot(day,t,LocalDateTime.now());boolean selected=!t.isBefore(start)&&t.isBefore(end)&&free;TextView cell=button(t.format(CLOCK),selected,()->selectRoomTime(room,t));cell.setTextColor(selected?BLACK:free?GREEN:RED);if(!selected)cell.setBackground(bg(free?0x222C7C55:0x334C2429,6,BORDER));cell.setEnabled(free);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));line.addView(cell,lp);}add(content,line,3);}
        LinearLayout legend=horizontal();for(String label:new String[]{"Available","Unavailable","Selected"}){TextView t=text("● "+label,11,label.equals("Available")?GREEN:label.equals("Unavailable")?RED:BLUE,false);legend.addView(t,new LinearLayout.LayoutParams(0,-2,1));}add(content,legend,12);add(content,button("Book",true,()->{if(!store.canBook(day,start,end)||!store.isFree(room.name,day,start,end)||!store.ownerFree(userEmail,day,start,end)){toast("Choose an available time.");return;}go(Screen.BOOKING_REVIEW);}),8);
    }
    private void selectRoomTime(BookingStore.Room room,LocalTime chosen){
        long desired=durationMinutes(), available=0;LocalTime cursor=chosen;
        while(cursor.isBefore(BookingRules.CLOSE)&&store.isFree(room.name,day,cursor,cursor.plusMinutes(30))&&store.ownerFree(userEmail,day,cursor,cursor.plusMinutes(30))){available+=30;cursor=cursor.plusMinutes(30);}
        if(available>=desired){start=chosen;end=start.plusMinutes(desired);render();}
        else if(available>0){final long shorter=available;confirm("Only "+durationLabel(shorter)+" available","Use the shorter booking duration?","Use Time",()->{start=chosen;end=start.plusMinutes(shorter);render();});}
        else toast("This time is unavailable.");
    }

    private void showBookingReview(){
        heading("Review Booking");
        boolean special=BookingRules.isSpecial(selectedRoom,start,end);
        LinearLayout c=card();
        detailsRow(c,"Room",selectedRoom);detailsRow(c,"Date",day.format(SHORT_DATE));
        detailsRow(c,"Time",interval(start,end));divider(c,7);
        add(c,text(special?"Approval Required":"Instant Confirmation",15,special?AMBER:GREEN,true),0);
        add(content,c,17);
        add(content,button(special?"Submit Request":"Confirm Booking",true,()->{
            submitDatabase(userEmail);
        }),9);
        add(content,link("Back to Room Details",()->go(Screen.ROOM_DETAILS)),0);
    }
    private void showMyBookings(boolean historical){
        heading(historical?"History":"My Bookings");
        toggle(content,"Upcoming","History",historical,
                ()->go(Screen.MY_BOOKINGS),()->go(Screen.EMP_HISTORY));
        int visible=0;
        for(BookingStore.Booking b:store.bookings()){
            if(!b.ownerEmail.equalsIgnoreCase(userEmail))continue;
            boolean closed=!BookingRules.occupies(b.status) || !b.date.atTime(b.end).isAfter(LocalDateTime.now());
            if(closed!=historical)continue;
            add(content,bookingListRow(b),9);visible++;
        }
        if(visible==0)add(content,text(historical?"No booking history yet.":"No upcoming bookings.",14,SECOND,false),15);
        if(!historical)add(content,button("Find Rooms",false,()->go(Screen.EMP_HOME)),12);
    }
    private View bookingListRow(BookingStore.Booking b){
        LinearLayout line=horizontal();line.setBackground(bg(SURFACE,10,BORDER));
        line.addView(stripe(shownColor(b),78));
        LinearLayout contentCol=vertical();pad(contentCol,12,11);
        add(contentCol,text(b.room,15,WHITE,true),4);
        if(manager())add(contentCol,text(b.ownerName,12,SECOND,false),4);
        if(!b.changeHistory.isEmpty())add(contentCol,text("Updated by Manager",12,BLUE,false),4);
        add(contentCol,text((b.date.equals(LocalDate.now())?"Today, ":b.date.equals(LocalDate.now().plusDays(1))?"Tomorrow, ":"")+b.date.format(SHORT_DATE)+" · "+interval(b),12,SECOND,false),5);
        if(screen==Screen.EMP_HOME)add(contentCol,text(durationLabel(Duration.between(b.start,b.end).toMinutes()),12,SECOND,false),4);
        add(contentCol,text(shownStatus(b),12,shownColor(b),true),0);
        line.addView(contentCol,new LinearLayout.LayoutParams(0,-2,1));
        TextView arrow=text("›",25,BLUE,false);arrow.setMinWidth(dp(35));
        line.addView(arrow);
        line.setOnClickListener(v->{bookingId=b.id;bookingDetailsOrigin=screen;go(Screen.BOOKING_DETAILS);});return line;
    }
    private void showBookingDetails(){
        BookingStore.Booking b=store.booking(bookingId);
        if(b==null||(!manager()&&!b.ownerEmail.equalsIgnoreCase(userEmail))){go(homeScreen());return;}
        heading("Booking Details");
        LinearLayout c=card();
        add(c,text(b.room,18,WHITE,true),7);
        add(c,text(shownStatus(b),14,shownColor(b),true),12);
        divider(c,7);
        detailsRow(c,"Date",b.date.format(SHORT_DATE));detailsRow(c,"Time",interval(b));
        if(manager())detailsRow(c,"Employee",b.ownerName);
        detailsRow(c,"Booking",b.id);
        if(!b.changeHistory.isEmpty()){divider(c,8);section(c,"Updated by Manager");add(c,text(b.changeHistory,13,SECOND,false),0);}
        add(content,c,18);
        if(!BookingRules.futureSlot(b.date,b.start,LocalDateTime.now())){
            add(content,text("This booking has already started or ended.",13,SECOND,false),0);return;
        }
        if(manager()) {
            if(store.canEdit(b))add(content,button("Edit Booking",true,()->beginEdit(b)),10);
            if(BookingRules.occupies(b.status))add(content,dangerButton("Cancel Booking",()->confirm(
                    "Cancel booking?","This will immediately release the room.","Cancel Booking",()->{
                        mutateDatabase(() -> store.managerCancel(b.id), () -> {
                            go(Screen.MANAGER_BOOKINGS);
                            toast("Booking cancelled. See History > Cancellations.");
                        });
                    })),0);
        } else {
            BookingStore.Request cancellation=store.pendingRequestFor(b.id,"CANCELLATION");
            BookingStore.Request special=store.pendingRequestFor(b.id,"SPECIAL");
            if(cancellation!=null){
                add(content,button("Withdraw Cancellation Request",false,()->confirm(
                        "Withdraw cancellation request?","Your booking will remain confirmed.","Withdraw",()->{
                            mutateDatabase(() -> store.withdraw(cancellation.id), () -> { render();toast("Cancellation request withdrawn"); });
                        })),0);
            } else if(special!=null){
                add(content,button("Withdraw Special Request",false,()->confirm(
                        "Withdraw booking request?","This room hold will be released.","Withdraw",()->{
                            mutateDatabase(() -> store.withdraw(special.id), () -> go(Screen.MY_BOOKINGS));
                        })),0);
            } else if("CONFIRMED".equals(b.status)) {
                add(content,dangerButton("Request Cancellation",()->confirm(
                        "Request cancellation?","Your room stays reserved until a manager approves.","Submit Request",()->{
                            mutateDatabase(() -> store.requestCancellation(b.id), this::render);
                        })),0);
            }
        }
    }

    // The manager schedule has a fixed room-name column and a horizontally scrolling grid.
    private BookingStore.Booking occupyingBooking(String room,LocalDate when,LocalTime s,LocalTime e){
        for(BookingStore.Booking b:store.bookings()){
            if(b.room.equals(room)&&b.date.equals(when)&&BookingRules.occupies(b.status)
                    && BookingRules.overlaps(b.start,b.end,s,e))return b;
        }
        return null;
    }
    private void showManagerHome(){
        heading("Room Schedule");
        LinearLayout dateRow=horizontal();
        TextView prev=link("‹",()->{day=day.minusDays(managerWeek?7:1);render();});prev.setGravity(Gravity.CENTER);prev.setMinWidth(dp(44));
        dateRow.addView(prev);
        TextView dateText=text(nice(day),15,WHITE,true);dateText.setGravity(Gravity.CENTER);
        dateRow.addView(dateText,new LinearLayout.LayoutParams(0,dp(48),1));
        dateText.setOnClickListener(v->datePicker());
        TextView next=link("›",()->{day=day.plusDays(managerWeek?7:1);render();});next.setGravity(Gravity.CENTER);next.setMinWidth(dp(44));
        dateRow.addView(next);dateRow.setBackground(bg(SURFACE,10,BORDER));
        add(content,dateRow,12);
        toggle(content,"Day","Week",managerWeek,
                ()->{managerWeek=false;render();},()->{managerWeek=true;render();});
        twoFields(content,button("Today",false,()->{day=LocalDate.now();render();}),valueField("Room type",scheduleFilter==0?"All Rooms":scheduleFilter==1?"Meeting":"Seminar",()->choose("Room Type",new String[]{"All Rooms","Meeting Rooms","Seminar Rooms"},i->{scheduleFilter=i;render();})));
        // Keep weekday selection and the date field in sync without rebuilding the grid.
        List<TextView> weekdayTiles = new ArrayList<>();
        if (managerWeek) {
            LinearLayout days = horizontal();
            LocalDate monday = day.with(DayOfWeek.MONDAY);
            for (int i = 0; i < 7; i++) {
                final LocalDate date = monday.plusDays(i);
                TextView tile = button(date.format(DateTimeFormatter.ofPattern("EEE\nd", Locale.ENGLISH)),
                        date.equals(day), () -> { day = date; render(); });
                tile.setTextSize(12);
                styleWeekday(tile, date, date.equals(day));
                weekdayTiles.add(tile);
                days.addView(tile, new LinearLayout.LayoutParams(0, dp(50), 1));
            }
            add(content, days, 10);
        }
        add(content, text(managerWeek
                ? "Swipe left or right to change dates. Scroll up or down for all rooms."
                : "Swipe left or right for times. Scroll up or down for all rooms.",
                12, SECOND, false), 8);
        createManagerGrid(dateText, weekdayTiles);
        LinearLayout legend=horizontal();
        for(String label:new String[]{"Vacant","Booked","Held"}){
            TextView t=text("● "+label,12,"Vacant".equals(label)?SECOND:"Booked".equals(label)?RED:AMBER,false);
            LinearLayout.LayoutParams p=lp(-2,-2);p.rightMargin=dp(15);legend.addView(t,p);
        }
        add(content,legend,20);
        add(content,button("Create Booking",true,()->go(Screen.MANAGER_CREATE)),12);
        add(content,navRow("Requests ("+pendingCount(null)+")",()->{cancellationTab=false;requestHistory=false;go(Screen.MANAGER_REQUESTS);}),0);
        add(content,navRow("Manage Bookings",()->go(Screen.MANAGER_BOOKINGS)),0);
    }
    private View navRow(String title,Runnable click){
        LinearLayout row=horizontal();row.setMinimumHeight(dp(53));
        row.addView(text(title,15,WHITE,true),new LinearLayout.LayoutParams(0,dp(53),1));
        row.addView(text("→",20,BLUE,true));row.setOnClickListener(v->click.run());return row;
    }
    private void styleWeekday(TextView tile, LocalDate date, boolean selected) {
        tile.setTextColor(selected ? BLACK : WHITE);
        tile.setBackground(bg(selected ? BLUE : SURFACE, 10, selected ? 0 : BORDER));
        tile.setElevation(dp(selected ? 1 : 0));
        tile.setSelected(selected);
        tile.setContentDescription(nice(date) + (selected ? ", selected" : ""));
    }

    /**
     * The page owns vertical scrolling; the timetable owns horizontal scrolling.
     * Keeping all room rows in the same layout avoids competing vertical scroll views.
     * Generated with assistance from OpenAI ChatGPT.
     */
    private void createManagerGrid(TextView dateText, List<TextView> weekdayTiles) {
        final boolean fullWeek = managerWeek;
        final LocalDate selectedDate = day;
        final LocalDate first = fullWeek ? day.with(DayOfWeek.MONDAY) : day;
        final int days = fullWeek ? 7 : 1;
        final int unit = dp(60), rowHeight = dp(54);
        final int dayWidth = 20 * unit;
        final int gap = fullWeek ? dp(14) : 0;
        final int stride = dayWidth + gap;
        final int gridWidth = days * dayWidth + (days - 1) * gap;
        final int dateHeight = fullWeek ? dp(36) : 0;
        final int headerHeight = dateHeight + dp(42);
        final int nameWidth = dp(116);
        LinearLayout outer = horizontal();
        outer.setGravity(Gravity.TOP);
        LinearLayout sticky = vertical();
        sticky.setBackgroundColor(0xFF181B22);
        TextView roomHeader = cell("Room", WHITE, 116);
        roomHeader.setBackground(bg(0xFF29343F, 5, BORDER));
        sticky.addView(roomHeader, new LinearLayout.LayoutParams(nameWidth, headerHeight));
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setFillViewport(false);
        hs.setHorizontalScrollBarEnabled(true);
        hs.setScrollbarFadingEnabled(false);
        LinearLayout all = vertical();
        all.setBackgroundColor(0xFF14161B);
        FrameLayout head = new FrameLayout(this);
        for (int d = 0; d < days; d++) {
            final int offset = d * stride;
            LocalDate date = first.plusDays(d);
            if (fullWeek) {
                TextView label = text(nice(date), 14, WHITE, true);
                label.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
                pad(label, 12, 0);
                label.setBackground(bg(d % 2 == 0 ? 0xFF30495D : 0xFF3B465D, 4, BLUE));
                FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dayWidth, dateHeight);
                p.leftMargin = offset;
                head.addView(label, p);
            }
            for (int t = 0; t < 20; t++) {
                TextView h = cell(BookingRules.OPEN.plusMinutes(t * 30L).format(CLOCK), SECOND, 60);
                FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(unit, dp(42));
                p.leftMargin = offset + t * unit;
                p.topMargin = dateHeight;
                head.addView(h, p);
            }
            if (fullWeek && d > 0) addDayBoundary(head, offset, gap, headerHeight);
        }
        all.addView(head, new LinearLayout.LayoutParams(gridWidth, headerHeight));

        int roomCount = 0;
        for (BookingStore.Room room : store.rooms()) {
            if ((scheduleFilter == 1 && room.seminar()) || (scheduleFilter == 2 && !room.seminar())) continue;
            roomCount++;
            TextView name = cell(room.name, WHITE, 116);
            name.setMaxLines(2);
            pad(name, 4, 2);
            name.setBackground(bg(0xFF252A33, 5, BORDER));
            sticky.addView(name, new LinearLayout.LayoutParams(nameWidth, rowHeight));
            FrameLayout row = new FrameLayout(this);
            for (int d = 0; d < days; d++) {
                final int offset = d * stride;
                final LocalDate date = first.plusDays(d);
                int t = 0;
                while (t < 20) {
                    final LocalTime time = BookingRules.OPEN.plusMinutes(t * 30L);
                    final BookingStore.Booking b = occupyingBooking(room.name, date, time, time.plusMinutes(30));
                    int span = 1;
                    if (b != null) {
                        while (t + span < 20 && occupyingBooking(room.name, date,
                                time.plusMinutes(span * 30L), time.plusMinutes((span + 1) * 30L)) == b) span++;
                    }
                    boolean held = b != null && "PENDING".equals(b.status);
                    TextView tile = text(b == null ? "" : b.ownerName + (span > 1 ? "\n" + interval(b) : ""),
                            12, b == null ? SECOND : held ? AMBER : RED, b != null);
                    tile.setGravity(Gravity.CENTER_VERTICAL);
                    tile.setMaxLines(2);
                    tile.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    pad(tile, b == null ? 0 : 5, 2);
                    tile.setBackground(bg(b == null ? 0xFF24242A : held ? 0xFF59482E : 0xFF59333D, 3, 0xFF38383E));
                    FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(span * unit - dp(1), rowHeight - dp(2));
                    p.leftMargin = offset + t * unit;
                    p.topMargin = dp(1);
                    row.addView(tile, p);
                    tile.setContentDescription(room.name + " " + date + " " + time + " " + (b == null ? "Vacant" : held ? "Held" : "Booked"));
                    tile.setOnClickListener(v -> {
                        if (b == null && !BookingRules.futureSlot(date, time, LocalDateTime.now())) {
                            toast("Select a future time."); return;
                        }
                        day = date; selectedRoom = room.name; start = time; end = time.plusMinutes(30);
                        if (b == null) go(Screen.MANAGER_CREATE);
                        else if ("PENDING".equals(b.status)) {
                            BookingStore.Request pending = store.pendingRequestFor(b.id, "SPECIAL");
                            if (pending != null) { requestId = pending.id; go(Screen.REQUEST_DETAILS); }
                        } else {
                            bookingId = b.id; bookingDetailsOrigin = Screen.MANAGER_HOME; go(Screen.BOOKING_DETAILS);
                        }
                    });
                    t += span;
                }
                if (date.equals(LocalDate.now())) {
                    long mins = Duration.between(BookingRules.OPEN, LocalTime.now()).toMinutes();
                    if (mins >= 0 && mins < 600) {
                        View marker = new View(this);
                        marker.setBackgroundColor(BLUE);
                        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(dp(2), rowHeight);
                        mp.leftMargin = offset + (int) (mins * unit / 30);
                        row.addView(marker, mp);
                    }
                }
                if (fullWeek && d > 0) addDayBoundary(row, offset, gap, rowHeight);
            }
            all.addView(row, new LinearLayout.LayoutParams(gridWidth, rowHeight));
        }
        if (roomCount == 0) {
            add(content, text("No active rooms match this filter.", 14, SECOND, false), 12);
            return;
        }
        // No fixed body height: all seven room rows participate in the page layout.
        outer.addView(sticky, new LinearLayout.LayoutParams(nameWidth, -2));
        hs.addView(all, new HorizontalScrollView.LayoutParams(gridWidth, -2));
        outer.addView(hs, new LinearLayout.LayoutParams(0, -2, 1));
        add(content, outer, 12);
        if (fullWeek) {
            hs.post(() -> {
                if (!hs.isAttachedToWindow() || screen != Screen.MANAGER_HOME) return;
                // Ensure even the final day can align with the left edge on wide displays.
                int viewport = hs.getWidth() - hs.getPaddingLeft() - hs.getPaddingRight();
                int trailing = Math.max(0, viewport - dayWidth);
                if (trailing > 0) {
                    ViewGroup.LayoutParams layout = all.getLayoutParams();
                    layout.width = gridWidth + trailing;
                    all.setLayoutParams(layout);
                    all.setPadding(0, 0, trailing, 0);
                }
                Runnable initialise = () -> {
                    if (!hs.isAttachedToWindow() || screen != Screen.MANAGER_HOME) return;
                    hs.scrollTo((selectedDate.getDayOfWeek().getValue() - 1) * stride, 0);
                    hs.setOnScrollChangeListener((v, x, y, oldX, oldY) -> {
                        if (screen != Screen.MANAGER_HOME || !hs.isAttachedToWindow()) return;
                        // Use the first visible day; the gap belongs to the following day.
                        int index = Math.min(days - 1, Math.max(0, (x + gap) / stride));
                        LocalDate visibleDate = first.plusDays(index);
                        if (visibleDate.equals(day)) return;
                        day = visibleDate;
                        dateText.setText(nice(day));
                        for (int i = 0; i < weekdayTiles.size(); i++) {
                            LocalDate date = first.plusDays(i);
                            styleWeekday(weekdayTiles.get(i), date, date.equals(day));
                        }
                    });
                };
                if (trailing > 0) {
                    all.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                        @Override public void onLayoutChange(View v, int l, int t, int r, int b,
                                int oldL, int oldT, int oldR, int oldB) {
                            all.removeOnLayoutChangeListener(this);
                            hs.post(initialise);
                        }
                    });
                } else initialise.run();
            });
        }
    }

    private void addDayBoundary(FrameLayout row, int offset, int gap, int height) {
        View gutter = new View(this);
        gutter.setBackgroundColor(0xFF10151E);
        FrameLayout.LayoutParams gutterParams = new FrameLayout.LayoutParams(gap, height);
        gutterParams.leftMargin = offset - gap;
        row.addView(gutter, gutterParams);
        View divider = new View(this);
        divider.setBackgroundColor(BLUE);
        FrameLayout.LayoutParams lineParams = new FrameLayout.LayoutParams(dp(3), height);
        lineParams.leftMargin = offset - dp(5);
        row.addView(divider, lineParams);
    }

    private void pickRoom(){
        String[] names=new String[store.rooms().size()];
        for(int i=0;i<names.length;i++)names[i]=store.rooms().get(i).name;
        if(names.length==0){toast("No active rooms.");return;}
        choose("Select Room",names,i->{selectedRoom=names[i];render();});
    }
    private void selectProxy(){
        DialogPanel panel=new DialogPanel(this,"Select Employee",true);android.widget.EditText search=new android.widget.EditText(this);search.setHint("Search name or email");search.setSingleLine();add(panel.body,search,10);LinearLayout results=vertical();add(panel.body,results,0);
        java.util.Map<String,String> people=store.employees();
        Runnable refresh=()->{results.removeAllViews();String q=search.getText().toString().toLowerCase(Locale.ROOT);for(java.util.Map.Entry<String,String> e:people.entrySet())if((e.getKey()+" "+e.getValue()).toLowerCase(Locale.ROOT).contains(q))add(results,button(e.getValue()+"\n"+e.getKey(),false,()->{proxyEmail=e.getKey();proxyName=e.getValue();panel.dismiss();render();}),6);};
        search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence x,int a,int c,int z){}public void onTextChanged(CharSequence x,int a,int b,int c){refresh.run();}public void afterTextChanged(android.text.Editable e){}});refresh.run();panel.show();
    }

    private void showManagerCreate(){
        heading("Create Booking");
        toggle(content,"Myself","Employee",managerBookingForEmployee,
                ()->{managerBookingForEmployee=false;render();},()->{managerBookingForEmployee=true;render();});
        if(managerBookingForEmployee){
            if(!store.employees().containsKey(proxyEmail)){proxyEmail="";proxyName="Select employee";}
            add(content,valueField("Employee",proxyName,this::selectProxy),11);
            if(remoteMode && store.employees().isEmpty())add(content,button("Add employee from API",false,this::openRemoteAccount),10);
        }
        add(content,valueField("Room",selectedRoom,this::pickRoom),11);
        twoFields(content,valueField("Date",day.format(SHORT_DATE),this::datePicker),valueField("Duration",durationLabel(durationMinutes()),this::durationPicker));
        twoFields(content,valueField("Start Time",start.format(CLOCK),()->timePicker(true)),valueField("End Time",end.format(CLOCK),()->timePicker(false)));
        boolean valid=BookingRules.validTimes(start,end)&&BookingRules.futureSlot(day,start,LocalDateTime.now());
        String beneficiary=managerBookingForEmployee?proxyEmail:userEmail;
        boolean free=valid&&(!managerBookingForEmployee||store.employees().containsKey(beneficiary))&&store.isFree(selectedRoom,day,start,end)&&store.ownerFree(beneficiary,day,start,end);
        LinearLayout line=horizontal();line.addView(stripe(free?GREEN:AMBER,26));
        TextView msg=text(free?"Available":"Check your time or choose another slot",14,free?GREEN:AMBER,true);
        LinearLayout.LayoutParams tp=lp(-2,-2);tp.leftMargin=dp(10);line.addView(msg,tp);
        add(content,line,14);
        add(content,button("Check Availability",false,()->{
            if(managerBookingForEmployee&&!store.employees().containsKey(beneficiary)){toast("Select an employee first.");return;}
            if(!store.canBook(day,start,end)){toast(store.validationError(day,start,end));return;}
            toast(store.isFree(selectedRoom,day,start,end)&&store.ownerFree(beneficiary,day,start,end)?"Room available":"Room or employee is unavailable.");
        }),10);
        add(content,button("Confirm Booking",true,()->{
            if(managerBookingForEmployee&&!store.employees().containsKey(beneficiary)){toast("Select an employee first.");return;}
            if(!store.canBook(day,start,end)){toast(store.validationError(day,start,end));return;}
            if(!store.isFree(selectedRoom,day,start,end)||!store.ownerFree(beneficiary,day,start,end)){toast("Room or employee is unavailable.");return;}
            confirm("Confirm booking?",selectedRoom+" · "+interval(start,end),"Confirm",()->{
                String email=managerBookingForEmployee?proxyEmail:userEmail;
                submitDatabase(email);
            });
        }),0);
    }
    private void showRequests(){
        heading("Requests");
        toggle(content,"Bookings ("+pendingCount("SPECIAL")+")","Cancellations ("+pendingCount("CANCELLATION")+")",cancellationTab,
                ()->{cancellationTab=false;render();},()->{cancellationTab=true;render();});
        LinearLayout switcher=horizontal();
        TextView pending=link("Pending",()->{requestHistory=false;render();});
        TextView history=link("History",()->{requestHistory=true;render();});
        pending.setTextColor(requestHistory?SECOND:BLUE);
        history.setTextColor(requestHistory?BLUE:SECOND);
        switcher.addView(pending,new LinearLayout.LayoutParams(0,-2,1));
        history.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);switcher.addView(history,new LinearLayout.LayoutParams(0,-2,1));
        add(content,switcher,14);
        int count=0;
        if (manager() && requestHistory && cancellationTab) {
            List<SqliteWorkspaceStore.DirectCancellation> direct = store.directCancellations();
            if (!direct.isEmpty()) {
                section(content, "Direct cancellations");
                for (SqliteWorkspaceStore.DirectCancellation event : direct) {
                    add(content, directCancellationRow(event), 10);
                    count++;
                }
            }
            section(content, "Cancellation requests");
        }
        int requestCount = 0;
        for(BookingStore.Request r:store.requests()){
            if(!r.type.equals(cancellationTab?"CANCELLATION":"SPECIAL"))continue;
            if(requestHistory ? "PENDING".equals(r.status) : !"PENDING".equals(r.status)) continue;
            BookingStore.Booking b=store.booking(r.bookingId);if(b==null)continue;
            count++;requestCount++;add(content,requestRow(r,b),10);
        }
        if (requestHistory && cancellationTab && requestCount == 0) {
            add(content, text(count == 0 ? "No cancellation history." : "No processed cancellation requests.",
                    14, SECOND, false), 0);
        } else if (count == 0) {
            add(content,text(requestHistory?"No request history.":"No pending requests.",14,SECOND,false),0);
        }
    }

    private View directCancellationRow(SqliteWorkspaceStore.DirectCancellation event) {
        com.example.workspacev3.model.BookingHistory h = event.audit;
        LinearLayout c = card();
        LinearLayout top = horizontal();
        top.addView(text(event.employeeName, 15, WHITE, true), new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(text("Cancelled", 12, RED, true));
        add(c, top, 6);
        add(c, text("Direct manager cancellation", 13, BLUE, true), 8);
        detailsRow(c, "Room", event.roomName);
        if (h.getOldDate() != null) detailsRow(c, "Booking date", nice(h.getOldDate()));
        if (h.getOldStartTime() != null && h.getOldEndTime() != null) {
            detailsRow(c, "Booking time", interval(h.getOldStartTime(), h.getOldEndTime()));
        }
        detailsRow(c, "Cancelled by", event.managerName);
        String changedAt = h.getChangedAt();
        try {
            changedAt = java.time.Instant.parse(changedAt).atZone(java.time.ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH));
        } catch (java.time.format.DateTimeParseException ignored) { /* Retain the stored value. */ }
        detailsRow(c, "Cancelled at", changedAt);
        if (h.getOldStatus() != null) detailsRow(c, "Previous status", h.getOldStatus());
        if (h.getReason() != null && !h.getReason().trim().isEmpty()) detailsRow(c, "Reason", h.getReason());
        add(c, link("View booking details", () -> {
            bookingId = h.getBookingId();
            bookingDetailsOrigin = Screen.MANAGER_REQUESTS;
            go(Screen.BOOKING_DETAILS);
        }), 0);
        return c;
    }

    private View requestRow(BookingStore.Request req,BookingStore.Booking b){
        LinearLayout outer=horizontal();outer.setBackground(bg(SURFACE,10,BORDER));
        outer.addView(stripe("PENDING".equals(req.status)?AMBER:GREY,90));
        LinearLayout info=vertical();pad(info,12,10);
        LinearLayout top=horizontal();top.addView(text(b.ownerName,15,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        top.addView(text(req.status.equals("PENDING")?"Pending":req.status,12,
                req.status.equals("PENDING")?AMBER:GREY,true));add(info,top,4);
        add(info,text(b.room,13,SECOND,false),4);
        add(info,text(b.date.format(SHORT_DATE)+" · "+interval(b),12,SECOND,false),5);
        add(info,text("Review  →",13,BLUE,true),0);
        outer.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        outer.setOnClickListener(v->{requestId=req.id;go(Screen.REQUEST_DETAILS);});return outer;
    }
    private void showRequestDetails(){
        BookingStore.Request r=store.request(requestId);
        BookingStore.Booking b=r==null?null:store.booking(r.bookingId);
        if(r==null||b==null){go(Screen.MANAGER_REQUESTS);return;}
        heading("Request Details");
        LinearLayout c=card();
        add(c,text("PENDING".equals(r.status)?"Pending Approval":r.status,14,
                "PENDING".equals(r.status)?AMBER:GREY,true),13);
        detailsRow(c,"Request","SPECIAL".equals(r.type)?"Special Booking":"Cancellation");
        detailsRow(c,"Employee",b.ownerName);
        detailsRow(c,"Room",b.room);
        detailsRow(c,"Date",b.date.format(SHORT_DATE));
        detailsRow(c,"Time",interval(b));
        if("CANCELLATION".equals(r.type)){
            divider(c,6);
            String message = "PENDING".equals(r.status) ? "Room stays booked until approval."
                    : "APPROVED".equals(r.status) ? "Cancellation approved. The room was released."
                    : "SUPERSEDED".equals(r.status) ? "This request was superseded by a direct manager cancellation."
                    : "This cancellation request is closed. See the booking for its current status.";
            add(c,text(message,13,SECOND,false),0);
        }
        add(content,c,18);
        if(!"PENDING".equals(r.status))return;
        boolean cancel="CANCELLATION".equals(r.type);
        if(!cancel&&store.canEdit(b))add(content,button("Edit Booking",false,()->beginEdit(b)),10);
        add(content,button(cancel?"Approve Cancellation":"Approve Booking",true,()->confirm(
                cancel?"Approve cancellation?":"Approve booking?",
                b.room+" · "+interval(b),"Approve",()->{
                    mutateDatabase(() -> store.decide(r.id,true), () -> { go(Screen.MANAGER_REQUESTS);toast("Request approved"); });
                })),11);
        add(content,dangerButton(cancel?"Reject Cancellation":"Reject Booking",()->confirm(
                cancel?"Reject cancellation?":"Reject booking?",
                b.room+" · "+interval(b),"Reject",()->{
                    mutateDatabase(() -> store.decide(r.id,false), () -> { go(Screen.MANAGER_REQUESTS);toast("Request rejected"); });
                })),0);
    }
    private void showManagerBookings(){
        heading("Manage Bookings");
        add(content,valueField("Date",day.format(SHORT_DATE),this::datePicker),14);
        int count=0;
        for(BookingStore.Booking b:store.bookings()){
            if(!b.date.equals(day))continue;
            count++;add(content,bookingListRow(b),9);
        }
        if(count==0)add(content,text("No bookings for this date.",14,SECOND,false),12);
        add(content,button("Create Booking",true,()->go(Screen.MANAGER_CREATE)),0);
    }
    private void showSettings(){
        heading("Account");
        LinearLayout c=card();detailsRow(c,"Name",userName);
        detailsRow(c,"Role",manager()?"Manager":"Employee");
        detailsRow(c,"Email",userEmail);add(content,c,17);
        add(content,button("Log Out",false,()->confirm("Sign out?","Return to Sign In?","Sign Out",this::logout)),11);
        add(content,link("Refresh local data",this::refreshDatabase),4);
        if(remoteMode){
            add(content,button(manager()?"User Management":"Remote Profile",true,this::openRemoteAccount),12);
            add(content,text("Coursework API test session. Booking data is local to this device. The server does not provide token authentication.",12,SECOND,false),0);
        }else add(content,text("Local demo mode. No remote API requests are made.",12,SECOND,false),0);
    }
    private void openRemoteAccount(){if(!remoteMode||RemoteSession.current()==null){toast("Sign in with the coursework API first.");return;}Intent intent=new Intent(this,RemoteAccountActivity.class);intent.putExtra("manage",true);startActivity(intent);}
    private int pendingCount(String type){int n=0;for(BookingStore.Request r:store.requests())if(r.status.equals("PENDING")&&(type==null||r.type.equals(type)))n++;return n;}
    private void beginEdit(BookingStore.Booking b){if(screen==Screen.REQUEST_DETAILS)bookingDetailsOrigin=Screen.MANAGER_REQUESTS;bookingId=b.id;selectedRoom=b.room;day=b.date;start=b.start;end=b.end;editReason="";go(Screen.MANAGER_EDIT);}
    private void showManagerEdit(){
        BookingStore.Booking b=store.booking(bookingId);if(!manager()||!store.canEdit(b)){toast("Booking cannot be edited.");go(Screen.MANAGER_BOOKINGS);return;}
        heading("Edit Booking");LinearLayout old=card();section(old,"Current booking");add(old,text(b.ownerName+" · "+b.room,15,WHITE,true),6);add(old,text(b.date.format(SHORT_DATE)+" · "+interval(b),13,SECOND,false),0);add(content,old,12);
        add(content,valueField("Room",selectedRoom,this::pickRoom),10);twoFields(content,valueField("Date",day.format(SHORT_DATE),this::datePicker),valueField("Duration",durationLabel(durationMinutes()),this::durationPicker));twoFields(content,valueField("Start Time",start.format(CLOCK),()->timePicker(true)),valueField("End Time",end.format(CLOCK),()->timePicker(false)));
        android.widget.EditText reason=new android.widget.EditText(this);reason.setHint("Reason (optional)");reason.setText(editReason);reason.setTextColor(WHITE);reason.setHintTextColor(SECOND);reason.setBackground(bg(SURFACE,8,BORDER));pad(reason,12,10);reason.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int z){}public void onTextChanged(CharSequence s,int a,int b,int c){editReason=s.toString();}public void afterTextChanged(android.text.Editable e){}});add(content,reason,14);
        boolean available=store.editAvailable(b,selectedRoom,day,start,end);add(content,text(available?"Available · No conflicts":"Room or employee is unavailable",14,available?GREEN:RED,true),14);
        add(content,button("Save Changes",true,()->confirm("Save changes?","The booking will be confirmed with the new details.","Save",()->{final String newRoom=selectedRoom, changeReason=editReason;final LocalDate newDate=day;final LocalTime newStart=start,newEnd=end;mutateDatabase(() -> store.managerEdit(b.id,newRoom,newDate,newStart,newEnd,changeReason),()->{go(Screen.BOOKING_DETAILS);toast("Booking updated");});})),10);add(content,link("Discard Changes",()->go(Screen.BOOKING_DETAILS)),0);
    }
    private void showProfile(){heading("Profile");LinearLayout c=card();detailsRow(c,"Name",userName);detailsRow(c,"Role",manager()?"Manager":"Employee");add(c,text(userEmail,14,SECOND,false),0);add(content,c,0);if(remoteMode)add(content,button("Remote Profile",true,this::openRemoteAccount),12);}

}
