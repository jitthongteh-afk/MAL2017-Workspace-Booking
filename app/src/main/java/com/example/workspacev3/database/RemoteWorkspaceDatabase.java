package com.example.workspacev3.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import com.example.workspacev3.api.CourseworkApi;
import com.example.workspacev3.model.UserReference;
import com.example.workspacev3.repository.UserReferenceRepository;
import java.util.HashMap;
import java.util.Map;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Keeps coursework API account references and bookings separate from the local demo database.
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class RemoteWorkspaceDatabase {
    private static final Map<String,DatabaseHelper> HELPERS=new HashMap<>();
    private RemoteWorkspaceDatabase(){}
    public static synchronized DatabaseHelper helper(Context context,String studentId,CourseworkApi.Environment environment){
        String verified=CourseworkApi.identifier(studentId,"Student ID");
        // Preserve existing university database names; isolate local server identities.
        String id=environment==CourseworkApi.Environment.LOCAL_TEST?"local-test:"+verified:verified;
        DatabaseHelper existing=HELPERS.get(id);
        if(existing!=null) return existing;
        try {
            byte[] bytes=MessageDigest.getInstance("SHA-256").digest(id.getBytes(StandardCharsets.UTF_8));
            StringBuilder name=new StringBuilder("workspace_remote_");
            for(byte b:bytes)name.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
            DatabaseHelper created=new DatabaseHelper(context.getApplicationContext(),name+".db");
            HELPERS.put(id,created);return created;
        }catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException("Cannot initialise remote workspace.");}
    }
    /** Sync only a verified, explicitly identified profile. Preserve stable local references. */
    public static long sync(DatabaseHelper helper,CourseworkApi.Account account){
        if(account.id==null||account.id.isEmpty()) throw new IllegalArgumentException("Read a verified user ID first.");
        String role=account.role(); UserReferenceRepository users=new UserReferenceRepository(helper);
        SQLiteDatabase db=helper.getWritableDatabase();db.beginTransaction();
        try {
            UserReference old=users.findByRemoteId(account.id), byEmail=users.findByEmail(account.email);
            if(byEmail!=null&&(old==null||byEmail.getLocalUserId()!=old.getLocalUserId())) throw new IllegalStateException("Email belongs to a different local identity. Verify the canonical server ID.");
            long id;
            if(old==null) id=users.createUserReference(account.id,account.name(),account.email,role);
            else {
                if(!old.getRole().equals(role)) throw new IllegalStateException("Remote role changed. Ask the lecturer to review the local identity before continuing.");
                id=old.getLocalUserId();
                if(!users.updateProfile(id,account.name(),account.email))throw new IllegalStateException("Could not update local account reference.");
            }
            db.setTransactionSuccessful();return id;
        } finally {db.endTransaction();}
    }
}
