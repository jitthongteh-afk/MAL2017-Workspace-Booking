package com.example.workspacev3;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.content.Intent;
import android.graphics.Color;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.example.workspacev3.api.CourseworkApi;
import com.example.workspacev3.api.RemoteSession;
import com.example.workspacev3.database.DatabaseHelper;
import com.example.workspacev3.database.RemoteWorkspaceDatabase;
import com.example.workspacev3.repository.UserReferenceRepository;
import com.example.workspacev3.util.AppExecutors;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Native coursework API login, employee registration and role-scoped user CRUD.
 * No passwords are stored, displayed in lists or sent to logs.
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class RemoteAccountActivity extends Activity {
    private static final ExecutorService NETWORK=Executors.newSingleThreadExecutor();
    private LinearLayout body;
    private TextView status;
    private boolean busy;
    private RemoteSession session;
    private CourseworkApi.Environment environment=CourseworkApi.Environment.UNIVERSITY;
    private String studentId="";
    private String selectedId="";
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if(getIntent().getBooleanExtra("manage",false)) {
            session=RemoteSession.current();
            if(session==null){finish();return;}
            studentId=session.studentId;environment=session.environment;
            showAccount();
        }else {RemoteSession.clear();showSignIn();}
    }
    private void page(String title,String description){
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(0xFF101116);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(24),dp(24),dp(24),dp(28));scroll.addView(body);setContentView(scroll);AmbientBackground.apply(this);
        label("WORKSPACE / "+environment.label,14,0xFFB4D2E8);label(title,26,Color.WHITE);label(description,14,0xFFC4CAD6);
        status=label("",14,0xFFF2CF87);
    }
    private TextView label(String text,int size,int color){TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(8),0,dp(8));body.addView(v);return v;}
    private EditText field(String hint,String value,boolean password){
        if(password)getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setText(value);e.setTextColor(Color.WHITE);e.setHintTextColor(0xFFC4CAD6);
        e.setInputType(password?InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_CLASS_TEXT);e.setSaveEnabled(false);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);body.addView(e,new LinearLayout.LayoutParams(-1,dp(56)));return e;
    }
    private void button(String text,Runnable action){Button b=new Button(this);b.setText(text);b.setAllCaps(false);body.addView(b,new LinearLayout.LayoutParams(-1,dp(52)));b.setOnClickListener(v->{if(!busy)action.run();});}
    private static String value(EditText e){return e.getText().toString().trim();}
    private static String secret(EditText e){String s=e.getText().toString();e.setText("");return s;}
    private void message(String text){status.setText(text);}
    private <T> void work(String operation,Supplier<T> task,Consumer<T> success){
        if(busy)return;busy=true;message(operation+"...");
        // Prevent navigation or field changes while a request is outstanding.
        enable(body,false);
        NETWORK.execute(()->{
            try{T result=task.get();AppExecutors.main(()->{if(isFinishing()||isDestroyed())return;busy=false;enable(body,true);success.accept(result);});}
            catch(RuntimeException e){
                String error=e instanceof CourseworkApi.ApiException||e instanceof IllegalStateException||e instanceof IllegalArgumentException?e.getMessage():"Operation could not be verified. Read the current server state before retrying.";
                AppExecutors.main(()->{if(isFinishing()||isDestroyed())return;busy=false;enable(body,true);message(error);});
            }
        });
    }
    private void enable(View view,boolean enabled){view.setEnabled(enabled);if(view instanceof android.view.ViewGroup){android.view.ViewGroup group=(android.view.ViewGroup)view;for(int i=0;i<group.getChildCount();i++)enable(group.getChildAt(i),enabled);}}
    private boolean universityMode(){return environment.isUniversity();}
    private void switchEnvironment(CourseworkApi.Environment next){
        boolean sameService=environment.isUniversity() && next.isUniversity();
        environment=next;
        if(!sameService){studentId=next==CourseworkApi.Environment.LOCAL_TEST?"LOCAL-DEMO":"";selectedId="";}
        showSignIn();
    }
    private void showSignIn(){
        page("API Sign In",environment==CourseworkApi.Environment.LOCAL_TEST
                ? "Local test server on this computer via USB. Start the server and configure adb reverse. Use only the synthetic test accounts. This is not the university server."
                : (environment==CourseworkApi.Environment.UNIVERSITY_USB?"Connect USB and enable the authorised computer VPN and port forwarding. This uses the live university service. ":"University network required. ")+"Use disposable test credentials only. The provided HTTP API returns passwords and has no token login. This is a limited coursework demonstration, not production authentication.");
        for(CourseworkApi.Environment option:CourseworkApi.Environment.values()){
            if(option!=environment) button("Switch to "+option.label,()->switchEnvironment(option));
        }
        EditText student=field("Student ID",studentId,false), user=field(universityMode()?"API username":"Verified API user ID",selectedId,false), password=field("Test password","",true);
        button("Sign in with coursework API",()->{
            studentId=value(student);selectedId=value(user);final String pw=secret(password);final String sid=studentId,id=selectedId;
            work("GET /read_user",()->{CourseworkApi api=new CourseworkApi(sid,environment);CourseworkApi.Account a=api.signIn(id,pw);RemoteWorkspaceDatabase.sync(RemoteWorkspaceDatabase.helper(getApplicationContext(),api.studentId(),api.environment()),a);return a;},a->{
                RemoteSession.start(new CourseworkApi(sid,environment).studentId(),a,environment);
                Intent next=new Intent(this,MainActivity.class);next.putExtra("remote",true);next.putExtra("email",a.email);next.putExtra("name",a.name());startActivity(next);finish();
            });
        });
        button("Create coursework employee account",()->{studentId=value(student);showCreate(false);});
        button("Initialise student database (once)",()->{studentId=value(student);final String sid=studentId;confirm("Initialise student database?",environment==CourseworkApi.Environment.LOCAL_TEST?"Use a synthetic local database ID. Skip this if already initialised.":"Use only your own assigned student ID. Skip this if the database already exists.",()->work("POST /create_student",()->{new CourseworkApi(sid,environment).createDatabase();return true;},ok->message("HTTP success: student database created.")));});
        button("Back to local demo",this::finish);
    }
    private void showCreate(boolean managed){
        page("Create employee","Creates a staff test account in the selected API database. Use only synthetic data. Manager accounts must be provisioned separately by an authorised setup procedure.");
        EditText student=managed?null:field("Student ID",studentId,false);
        EditText username=field("Username","",false), first=field("First name","",false),last=field("Last name","",false),email=field("Disposable email","",false),contact=field("Test contact number","",false),password=field("Disposable password (8+ characters)","",true);
        button("Create employee",()->{
            if(!managed)studentId=value(student);final String sid=studentId,u=value(username),f=value(first),l=value(last),e=value(email),c=value(contact),p=secret(password);
            work("POST /create_user",()->{CourseworkApi api=managed?managerApi():new CourseworkApi(sid,environment);api.createEmployee(u,p,f,l,e,c);return true;},ok->{message(universityMode()?"HTTP success: employee created. Use the username to sign in or find the user.":"HTTP success: employee created. Obtain the canonical user ID from Read All Users or Swagger before signing in.");});
        });
        button("Back",()->{if(managed)showAccount();else showSignIn();});
    }
    private CourseworkApi sessionApi(){
        session.requireActive();CourseworkApi api=session.api();CourseworkApi.Account live=api.read(session.account);
        if(!live.username.equals(session.account.username)||!live.email.equals(session.account.email)||!live.role().equals(session.account.role()))throw new IllegalStateException("Account identity or role changed. Sign out and sign in again.");
        return api;
    }
    private CourseworkApi managerApi(){session.requireManager();return sessionApi();}
    private void showAccount(){
        if(session==null||!session.active()){finish();return;}
        page(session.account.isManager()?"User Management":"My Profile","API environment: "+environment.label+"\nAccount: "+session.account.name()+" | "+session.account.role()+"\nStudent database: "+studentId+"\nPasswords are not shown. Booking records stay on this device.");
        button("Read my profile",()->work("GET /read_user",()->sessionApi().read(session.account),a->showDetails(a,false)));
        if(session.account.isManager()){
            button("Read all users",()->work("GET /read_all_users",()->managerApi().list(),this::showList));
            button("Create employee",()->showCreate(true));
            EditText id=field(universityMode()?"Employee username":"Verified employee user ID",selectedId,false);
            button(universityMode()?"Find user by username":"Find user by ID",()->{selectedId=value(id);final String key=selectedId;work("GET /read_user",()->managerApi().read(key),a->showDetails(a,true));});
        }
        button("Return to workspace",this::finish);
    }
    private void showList(List<CourseworkApi.Account> accounts){
        page("Remote users",universityMode()?"Read All Users succeeded. Requests use usernames; the database ID is retained for identity verification.":"Read All Users succeeded. If the server omits the user ID, obtain it from Swagger or the lecturer before reading, editing or deleting that account.");
        message("HTTP success: "+accounts.size()+" user record(s).");
        for(CourseworkApi.Account a:accounts){
            label(a.name()+" | "+a.username+"\n"+a.email+" | "+a.type+"\n"+(universityMode()?"Database ID: ":"User ID: ")+(a.id==null?"Not returned by API":a.id),14,Color.WHITE);
            if(a.id!=null)button("Read "+a.username,()->work("GET /read_user",()->managerApi().read(a),v->showDetails(v,true)));
            else if(universityMode())button("Read "+a.username,()->work("GET /read_user",()->managerApi().read(a.username),v->showDetails(v,true)));
        }
        button("Back to user management",this::showAccount);
    }
    private void showDetails(CourseworkApi.Account a,boolean managed){
        page("User profile",(universityMode()?"Verified database ID: ":"Verified user ID: ")+a.id+"\nUsername: "+a.username+"\nName: "+a.name()+"\nEmail: "+a.email+"\nContact: "+a.contact+"\nAccount type: "+a.type);
        message("HTTP success: profile retrieved.");
        boolean own=session.account.id.equals(a.id);
        if(own||managed&&session.account.isManager()&&a.isEmployee())button("Edit profile",()->showEdit(a,own));
        if(managed&&session.account.isManager()&&a.isEmployee()&&!own){
            button("Add to local employee directory",()->work("Read and sync employee",()->{CourseworkApi.Account fresh=managerApi().read(a);if(!fresh.isEmployee())throw new IllegalStateException("Employee role required.");RemoteWorkspaceDatabase.sync(RemoteWorkspaceDatabase.helper(getApplicationContext(),studentId,environment),fresh);return true;},ok->message("Employee reference saved locally. Return to workspace for proxy booking.")));
            button("Delete unused test account",()->confirm("Delete "+a.username+"?","This permanently deletes the remote user. Only employees that have no local user reference can be deleted here.",()->work("DELETE /delete_user",()->{
                CourseworkApi api=managerApi();CourseworkApi.Account fresh=api.read(a);if(!fresh.isEmployee()||session.account.id.equals(fresh.id)||!fresh.username.equals(a.username)||!fresh.email.equals(a.email))throw new IllegalStateException("User identity changed or deletion is not permitted.");
                DatabaseHelper helper=RemoteWorkspaceDatabase.helper(getApplicationContext(),studentId,environment);UserReferenceRepository refs=new UserReferenceRepository(helper);
                if(refs.findByRemoteId(fresh.id)!=null||refs.findByEmail(fresh.email)!=null)throw new IllegalStateException("Local reference exists. Preserve booking history; deletion is disabled for this account.");
                api.delete(fresh);return true;
            },ok->{showAccount();message("HTTP success: unused employee deleted.");})));
        }
        button("Back",this::showAccount);
    }
    private void showEdit(CourseworkApi.Account a,boolean own){
        page("Edit profile","Username, email, account type and user ID are kept unchanged. The API requires every field, including a password, when updating. Use only a disposable password.");
        EditText first=field("First name",a.firstName,false),last=field("Last name",a.lastName,false),contact=field("Test contact number",a.contact,false),password=field("New or existing test password","",true);
        button("Save profile",()->{
            String f=value(first),l=value(last),c=value(contact),p=secret(password);
            work("PUT /update_user",()->{
                CourseworkApi api=own?sessionApi():managerApi();CourseworkApi.Account fresh=api.read(a);
                if(!fresh.username.equals(a.username)||!fresh.email.equals(a.email)||!fresh.type.equals(a.type)||(!own&&!fresh.isEmployee()))throw new IllegalStateException("Account identity or role changed. Read the profile again.");
                api.update(fresh,p,f,l,c);
                CourseworkApi.Account updated=api.read(a);
                if(!updated.username.equals(fresh.username)||!updated.email.equals(fresh.email)||!updated.type.equals(fresh.type)||!updated.firstName.equals(f)||!updated.lastName.equals(l)||!updated.contact.equals(c))throw new IllegalStateException("Update response received, but the read-back fields differ. Verify the remote profile before retrying.");
                DatabaseHelper helper=RemoteWorkspaceDatabase.helper(getApplicationContext(),studentId,environment);
                if(new UserReferenceRepository(helper).findByRemoteId(a.id)!=null)RemoteWorkspaceDatabase.sync(helper,updated);
                return updated;
            },updated->{if(own){RemoteSession.clear();page("Profile updated","The remote update was verified. Sign in again to refresh your session.");button("Return to sign in",()->{Intent i=new Intent(this,LoginActivity.class);i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);startActivity(i);finish();});}else{showDetails(updated,true);message("HTTP success: profile updated and read back.");}});
        });
        button("Cancel",()->showDetails(a,!own));
    }
    private void confirm(String title,String content,Runnable action){new AlertDialog.Builder(this).setTitle(title).setMessage(content).setNegativeButton("Cancel",null).setPositiveButton("Confirm",(d,w)->action.run()).show();}
    @Override public void onBackPressed(){if(!busy)super.onBackPressed();}
}
