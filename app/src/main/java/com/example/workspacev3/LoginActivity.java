package com.example.workspacev3;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.EditText;
import android.util.Log;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.UUID;

/** Native XML login. Local demo only; no server or email verification. */
public final class LoginActivity extends Activity {
    private boolean register;
    private SharedPreferences accounts;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        com.example.workspacev3.api.RemoteSession.clear();
        accounts = getSharedPreferences("demo_accounts", MODE_PRIVATE);
        register = state != null && state.getBoolean("register");
        show(register);
    }
    @Override protected void onSaveInstanceState(Bundle out){ super.onSaveInstanceState(out);out.putBoolean("register",register); }
    private String digest(String password,String salt){
        try { byte[] bytes=MessageDigest.getInstance("SHA-256").digest((salt+":"+password).getBytes(StandardCharsets.UTF_8));
            StringBuilder result=new StringBuilder(); for(byte b:bytes) result.append(String.format(Locale.ROOT,"%02x",b&255)); return result.toString();
        } catch(Exception ex){throw new IllegalStateException(ex);}
    }
    private void show(boolean signingUp){
        register=signingUp;
        setContentView(signingUp?R.layout.activity_register:R.layout.activity_login);
        PasswordVisibility.bind(findViewById(R.id.auth_password));
        AmbientBackground.apply(this);
        EditText email=findViewById(R.id.auth_email), password=findViewById(R.id.auth_password);
        findViewById(R.id.auth_switch).setOnClickListener(v->show(!register));
        GlassMotion.bind(findViewById(R.id.auth_submit));
        GlassMotion.bind(findViewById(R.id.auth_switch));
        findViewById(R.id.auth_submit).setOnClickListener(v->{
            String em=email.getText().toString().trim().toLowerCase(Locale.ROOT), pw=password.getText().toString();
            if(em.isEmpty()){email.setError("Email is required");return;}
            if(pw.isEmpty()){password.setError("Password is required");return;}
            if(register){
                EditText name=findViewById(R.id.auth_name); String n=name.getText().toString().trim();
                if(n.isEmpty()){name.setError("Name is required");return;}
                if(!android.util.Patterns.EMAIL_ADDRESS.matcher(em).matches()||em.endsWith("@workspace.demo")){email.setError("Enter a company email address");return;}
                if(pw.length()<8){password.setError("Use at least 8 characters");return;}
                if(accounts.contains(em+":hash")){email.setError("Account already exists");return;}
                String salt=UUID.randomUUID().toString();
                accounts.edit().putString(em+":name",n).putString(em+":salt",salt).putString(em+":hash",digest(pw,salt)).apply();
                DialogPanel panel=new DialogPanel(this,"Demo account created",false);android.widget.TextView info=new android.widget.TextView(this);info.setText("No verification email is sent in this local demo.");info.setTextColor(0xFFF7F7FA);panel.body.addView(info);android.widget.Button ok=new android.widget.Button(this);ok.setText("Sign In");ok.setOnClickListener(x->{panel.dismiss();show(false);});panel.body.addView(ok);panel.show();return;
            }
            String n=null;
            if(BookingStore.DEMO_EMPLOYEE.equals(em)&&BookingStore.EMPLOYEE_PASSWORD.equals(pw))n="Employee Demo";
            else if(BookingStore.DEMO_MANAGER.equals(em)&&BookingStore.MANAGER_PASSWORD.equals(pw))n="Manager Demo";
            else if(accounts.contains(em+":hash")&&digest(pw,accounts.getString(em+":salt", "")).equals(accounts.getString(em+":hash","")))n=accounts.getString(em+":name","Employee");
            if(n==null){password.setError("Invalid email or password.");return;}
            Intent next=new Intent(this,MainActivity.class);next.putExtra("email",em);next.putExtra("name",n);startActivity(next);finish();
        });
        android.widget.Button remoteButton=new android.widget.Button(this);remoteButton.setText("Coursework API (test accounts)");remoteButton.setAllCaps(false);remoteButton.setOnClickListener(v->startActivity(new Intent(this,RemoteAccountActivity.class)));
        ((android.widget.LinearLayout)findViewById(R.id.auth_form)).addView(remoteButton);
        findViewById(R.id.auth_form).post(()->{android.view.View f=findViewById(R.id.auth_form);if(f!=null)Log.i("WorkspaceV4","auth form="+f.getWidth()+"x"+f.getHeight());});
    }
    @Override public void onBackPressed(){if(register)show(false);else super.onBackPressed();}
}
