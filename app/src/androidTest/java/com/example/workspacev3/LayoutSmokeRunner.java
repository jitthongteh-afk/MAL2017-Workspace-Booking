package com.example.workspacev3;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/** Device smoke test. Run against a disposable emulator: gradlew :app:connectedDebugAndroidTest. */
public final class LayoutSmokeRunner extends Instrumentation {
    @Override public void onCreate(Bundle arguments){super.onCreate(arguments);start();}
    private void require(boolean yes,String detail){if(!yes)throw new AssertionError(detail);}
    private boolean hasText(View v,String text){
        if(v instanceof TextView && text.contentEquals(((TextView)v).getText()))return true;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(hasText(g.getChildAt(i),text))return true;}
        return false;
    }
    private void checkLogin(String email,String password,String expected){
        Intent launch=new Intent(getTargetContext(),LoginActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Activity login=startActivitySync(launch);waitForIdleSync();
        ActivityMonitor monitor=addMonitor(MainActivity.class.getName(),null,false);
        runOnMainSync(()->{
            View form=login.findViewById(R.id.auth_form);View submit=login.findViewById(R.id.auth_submit);
            require(form!=null&&form.isShown()&&form.getWidth()>0&&form.getHeight()>0,"Login form not visible");
            require(submit!=null&&submit.isShown()&&submit.getHeight()>0,"Sign In action not visible");
            ((EditText)login.findViewById(R.id.auth_email)).setText(email);
            ((EditText)login.findViewById(R.id.auth_password)).setText(password);
            submit.performClick();
        });
        Activity workspace=waitForMonitorWithTimeout(monitor,10000);removeMonitor(monitor);
        require(workspace!=null,"Workspace activity did not open");waitForIdleSync();
        runOnMainSync(()->{
            View content=workspace.findViewById(R.id.content);
            require(content!=null&&content.isShown()&&content.getWidth()>0&&content.getHeight()>0,"Workspace content not visible");
            require(hasText(content,expected),"Expected screen: "+expected);
            workspace.finish();
        });
        waitForIdleSync();
    }
    private void checkRules(){
        String key="test_"+UUID.randomUUID();Context base=getTargetContext();
        Context isolated=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences(key,mode);}};
        try{
            BookingStore store=new BookingStore(isolated);LocalDate d=LocalDate.now().plusDays(7);
            LocalTime a=LocalTime.of(10,0),b=LocalTime.of(12,0),c=LocalTime.of(12,30);
            require(!BookingRules.isSpecial("Meeting Room 1",a,b),"2 hours is instant");
            require(BookingRules.isSpecial("Meeting Room 1",a,c),"2.5 hours needs approval");
            require(BookingRules.isSpecial("Seminar Room 1",a,b),"Seminar requires approval");
            BookingStore.Booking normal=store.submit("Meeting Room 1",BookingStore.DEMO_EMPLOYEE,"Employee Demo",d,a,b,false,"Employee");
            require(normal!=null&&"CONFIRMED".equals(normal.status),"Instant booking");
            require(store.requestCancellation(normal.id,BookingStore.DEMO_EMPLOYEE),"Cancellation request");
            BookingStore.Request request=store.pendingRequestFor(normal.id,"CANCELLATION");
            require(request!=null&&!store.isFree(normal.room,d,a,b),"Cancellation keeps room occupied");
            require(store.withdraw(request.id,BookingStore.DEMO_EMPLOYEE),"Withdraw cancellation");
            require("CONFIRMED".equals(normal.status)&&!store.isFree(normal.room,d,a,b),"Withdrawal keeps original booking");
            require(!store.decide(request.id,true),"Withdrawn request cannot be approved");
            require(store.submit("Meeting Room 2",BookingStore.DEMO_EMPLOYEE,"Employee Demo",d,a,b,false,"Employee")==null,"Employee cannot overlap across rooms");
            BookingStore.Booking special=store.submit("Seminar Room 1",BookingStore.DEMO_EMPLOYEE,"Employee Demo",d,b,c,false,"Employee");
            require(special!=null&&"PENDING".equals(special.status),"Special hold");
            require(store.submit(special.room,BookingStore.DEMO_MANAGER,"Manager Demo",d,b,c,true,"Manager")==null,"Manager cannot override hold");
            BookingStore.Request pending=store.pendingRequestFor(special.id,"SPECIAL");
            require(store.decide(pending.id,true)&&"CONFIRMED".equals(special.status),"Manager approval");
            BookingStore restored=new BookingStore(isolated);require("CONFIRMED".equals(restored.booking(special.id).status),"Persisted approval");
        }finally{base.getSharedPreferences(key,Context.MODE_PRIVATE).edit().clear().commit();base.deleteSharedPreferences(key);}
    }
    private void checkResultLayouts(){
        BookingStore store=new BookingStore(getTargetContext());
        LocalDate date=LocalDate.now().plusDays(180);
        while(!store.ownerFree(BookingStore.DEMO_EMPLOYEE,date,LocalTime.of(9,0),LocalTime.of(11,0))||!store.isFree("Meeting Room 1",date,LocalTime.of(9,0),LocalTime.of(10,0))||!store.isFree("Seminar Room 1",date,LocalTime.of(10,0),LocalTime.of(11,0)))date=date.plusDays(1);
        BookingStore.Booking normal=store.submit("Meeting Room 1",BookingStore.DEMO_EMPLOYEE,"Employee Demo",date,LocalTime.of(9,0),LocalTime.of(10,0),false,"Employee");
        BookingStore.Booking special=store.submit("Seminar Room 1",BookingStore.DEMO_EMPLOYEE,"Employee Demo",date,LocalTime.of(10,0),LocalTime.of(11,0),false,"Employee");
        require(normal!=null&&special!=null,"Result fixtures created");
        for(BookingStore.Booking booking:new BookingStore.Booking[]{normal,special}){
            Intent i=new Intent(getTargetContext(),BookingResultActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("bookingId",booking.id).putExtra("email",BookingStore.DEMO_EMPLOYEE);
            Activity a=startActivitySync(i);waitForIdleSync();
            runOnMainSync(()->{View title=a.findViewById(R.id.result_title);require(title!=null&&title.isShown()&&title.getWidth()>0&&title.getHeight()>0,"Result title visible");require(hasText(a.findViewById(android.R.id.content),"CONFIRMED".equals(booking.status)?"Booking Confirmed":"Pending Approval"),"Result title matches booking");a.finish();});waitForIdleSync();
        }
        store.managerCancel(normal.id);
        BookingStore.Request pending=store.pendingRequestFor(special.id,"SPECIAL");if(pending!=null)store.withdraw(pending.id,BookingStore.DEMO_EMPLOYEE);
    }
    @Override public void onStart(){
        Bundle result=new Bundle();
        try{
            checkLogin(BookingStore.DEMO_EMPLOYEE,BookingStore.EMPLOYEE_PASSWORD,"Find a room");
            checkLogin(BookingStore.DEMO_MANAGER,BookingStore.MANAGER_PASSWORD,"Room Schedule");
            checkRules();checkResultLayouts();result.putString("stream","\nPASS: login, both role screens, booking and cancellation state, confirmed/pending result layouts.\n");finish(Activity.RESULT_OK,result);
        }catch(Throwable error){result.putString("stream","\nFAIL: "+android.util.Log.getStackTraceString(error)+"\n");finish(Activity.RESULT_CANCELED,result);}
    }
}
