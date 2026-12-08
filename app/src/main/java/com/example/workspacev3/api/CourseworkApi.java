package com.example.workspacev3.api;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Coursework HTTP API. Test accounts only; no server-side authentication is documented.
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class CourseworkApi {
    public static final String BASE = "http://10.240.72.28/comp2000/coursework/";
    public enum Environment {
        UNIVERSITY(BASE, "University REST API (Direct)"),
        UNIVERSITY_USB("http://127.0.0.1:8002/comp2000/coursework/", "University REST API (USB)"),
        LOCAL_TEST("http://127.0.0.1:8000/comp2000/coursework/", "Local REST API (USB)");
        public final String base, label;
        Environment(String base, String label) { this.base=base; this.label=label; }
        public boolean isUniversity() { return this != LOCAL_TEST; }
    }
    private final String studentId;
    private final Environment environment;

    public static final class ApiException extends RuntimeException {
        public final int status;
        ApiException(int status, String message) { super(message); this.status=status; }
    }

    /** Public profile, deliberately without a password field. */
    public static final class Account {
        public final String id, username, firstName, lastName, email, contact, type;
        Account(String id, String username, String firstName, String lastName, String email, String contact, String type) {
            this.id=id; this.username=username; this.firstName=firstName; this.lastName=lastName;
            this.email=email; this.contact=contact; this.type=type;
        }
        public String name() { return (firstName+" "+lastName).trim(); }
        public boolean isManager() { return "admin".equals(type.toLowerCase(Locale.ROOT)); }
        public boolean isEmployee() { return "staff".equalsIgnoreCase(type) || "student".equalsIgnoreCase(type); }
        public String role() { if (isManager()) return "MANAGER"; if (isEmployee()) return "EMPLOYEE"; throw new ApiException(200,"Unsupported account type. Ask the lecturer to confirm the role mapping."); }
    }

    public CourseworkApi(String studentId) { this(studentId,Environment.UNIVERSITY); }
    public CourseworkApi(String studentId, Environment environment) {
        this.studentId=identifier(studentId,"Student ID");
        this.environment=java.util.Objects.requireNonNull(environment);
    }
    public Environment environment() { return environment; }
    private String networkHint() { return environment==Environment.LOCAL_TEST
            ? " Check the local server and adb reverse tcp:8000 tcp:8000."
            : environment==Environment.UNIVERSITY_USB
            ? " Check the computer VPN, port proxy and adb reverse tcp:8002 tcp:8002."
            : " Check the tablet's university network/VPN route."; }
    public String studentId() { return studentId; }
    public static String identifier(String id, String label) {
        String value=id==null?"":id.trim();
        if (!value.matches("[A-Za-z0-9_.@-]{1,128}") || ".".equals(value) || "..".equals(value))
            throw new ApiException(0,label+" must be a verified identifier (letters, numbers, underscore, dot, @ or hyphen).");
        return value;
    }
    // University routes use username; the local test server still uses user_id.
    private String lookupLabel() { return environment.isUniversity()?"Username":"User ID"; }
    private String userPath(String action,String key) { return action+"/"+studentId+"/"+identifier(key,lookupLabel()); }
    private String lookupKey(Account account) {
        return identifier(environment.isUniversity()?account.username:account.id,lookupLabel());
    }
    public void createDatabase() { success("POST","create_student/"+studentId,null,"Student database created successfully"); }
    public void createEmployee(String username,String password,String first,String last,String email,String contact) {
        if(environment.isUniversity()) identifier(username,"Username");
        success("POST","create_user/"+studentId,body(username,password,first,last,email,contact,"staff"),"User created successfully");
    }
    public List<Account> list() {
        JSONObject result=call("GET","read_all_users/"+studentId,null);
        try {
            JSONArray users=result.getJSONArray("users"); List<Account> profiles=new ArrayList<>();
            for(int i=0;i<users.length();i++) profiles.add(profile(users.getJSONObject(i),null));
            return profiles;
        } catch(JSONException e) { throw invalidResponse(); }
    }
    public Account read(String key) { return profile(readObject(key),identifier(key,lookupLabel())); }
    /** Re-read by the environment-specific path and reject a replaced identity. */
    public Account read(Account expected) {
        Account actual=read(lookupKey(expected));
        if(expected.id==null || !expected.id.equals(actual.id) || !expected.username.equals(actual.username))
            throw new ApiException(200,"The account identity changed. Read the profile again before continuing.");
        return actual;
    }
    /** Limited client-side comparison, not a secure server login or token exchange. */
    public Account signIn(String key,String password) {
        if (password==null || password.isEmpty()) throw new ApiException(0,"Password is required.");
        JSONObject user=readObject(key);
        try {
            String remotePassword=user.getString("password");
            if (!MessageDigest.isEqual(password.getBytes(StandardCharsets.UTF_8),remotePassword.getBytes(StandardCharsets.UTF_8)))
                throw new ApiException(401,"Invalid "+lookupLabel().toLowerCase(Locale.ROOT)+" or password.");
            Account account=profile(user,identifier(key,lookupLabel())); account.role(); return account;
        } catch(JSONException e) { throw invalidResponse(); }
    }
    /** Preserve username, email and role to avoid changing a remote identity accidentally. */
    public void update(Account account,String password,String first,String last,String contact) {
        success("PUT",userPath("update_user",lookupKey(account)),body(account.username,password,first,last,account.email,contact,account.type),"User updated successfully");
    }
    public void delete(Account account) { success("DELETE",userPath("delete_user",lookupKey(account)),null,"User deleted successfully"); }
    private JSONObject readObject(String id) {
        try { return call("GET",userPath("read_user",id),null).getJSONObject("user"); }
        catch(JSONException e) { throw invalidResponse(); }
    }
    private Account profile(JSONObject user,String requestedKey) {
        try {
            String username=user.getString("username");
            String id;
            if(environment.isUniversity()) {
                // The live service returns a stable _id distinct from the username path key.
                String returned=user.optString("_id","");
                if(returned.isEmpty()||"null".equals(returned)) {
                    // A list may omit the database ID; an individual read must supply it.
                    if(requestedKey!=null) throw invalidResponse();
                    id=null;
                } else {
                    id=identifier(returned,"Returned database ID");
                }
                String returnedUsername=identifier(username,"Returned username");
                if(!username.equals(returnedUsername) || (requestedKey!=null && !requestedKey.equals(returnedUsername)))
                    throw new ApiException(200,"The returned username differs from the requested username.");
            } else {
                String returned=user.optString("user_id","");
                if(returned.isEmpty()||"null".equals(returned)) returned=user.optString("id","");
                if("null".equals(returned)) returned="";
                // Only a successfully read local path can supply a missing local ID.
                id=returned.isEmpty()?requestedKey:identifier(returned,"Returned user ID");
                if(requestedKey!=null && !returned.isEmpty() && !requestedKey.equals(id))
                    throw new ApiException(200,"The returned user ID differs from the requested ID. Use the canonical server ID.");
            }
            String email=user.getString("email").trim().toLowerCase(Locale.ROOT);
            if(!email.contains("@")||email.endsWith("@workspace.demo")) throw invalidResponse();
            return new Account(id,username,user.getString("firstname"),user.getString("lastname"),email,user.getString("contact"),user.getString("usertype"));
        } catch(JSONException e) { throw invalidResponse(); }
    }
    private static String required(String value,String label) {
        if(value==null||value.trim().isEmpty()||value.length()>256) throw new ApiException(0,label+" is required (maximum 256 characters).");
        return value.trim();
    }
    private static JSONObject body(String username,String password,String first,String last,String email,String contact,String type) {
        if(password==null||password.length()<8||password.length()>256) throw new ApiException(0,"Use a disposable password of 8 to 256 characters.");
        String address=required(email,"Email").toLowerCase(Locale.ROOT);
        if(!address.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")||address.endsWith("@workspace.demo")) throw new ApiException(0,"Enter a disposable test email address, not a local demo address.");
        try { return new JSONObject().put("username",required(username,"Username")).put("password",password)
                .put("firstname",required(first,"First name")).put("lastname",required(last,"Last name"))
                .put("email",address).put("contact",required(contact,"Test contact number")).put("usertype",type); }
        catch(JSONException e) { throw invalidResponse(); }
    }
    private void success(String method,String path,JSONObject body,String expected) {
        JSONObject result=call(method,path,body);
        if(!expected.equalsIgnoreCase(result.optString("message", "").trim()))
            throw new ApiException(200,"Unexpected success response. Read the server state before repeating the operation.");
    }
    private JSONObject call(String method,String path,JSONObject body) {
        HttpURLConnection connection=null;
        try {
            URL url=new URL(environment.base+path);
            connection=(HttpURLConnection)(environment!=Environment.UNIVERSITY
                    ?url.openConnection(java.net.Proxy.NO_PROXY):url.openConnection());
            connection.setConnectTimeout(8000); connection.setReadTimeout(10000);
            connection.setInstanceFollowRedirects(false); connection.setUseCaches(false);
            connection.setRequestMethod(method); connection.setRequestProperty("Accept","application/json");
            // The university nginx virtual host requires the original HTTP Host value.
            if(environment==Environment.UNIVERSITY_USB) connection.setRequestProperty("Host","10.240.72.28");
            if(body!=null) {
                byte[] data=body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setDoOutput(true); connection.setRequestProperty("Content-Type","application/json; charset=UTF-8");
                connection.setFixedLengthStreamingMode(data.length);
                try(OutputStream out=connection.getOutputStream()){out.write(data);}
                finally {java.util.Arrays.fill(data,(byte)0);}
            }
            int code=connection.getResponseCode();
            if(code<200||code>=300) throw new ApiException(code,"HTTP "+code+ (code==404?" - record or database not found.":code==400?" - invalid request or duplicate data.":" - API request failed."));
            try(InputStream in=connection.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
                byte[] chunk=new byte[4096]; int count;
                while((count=in.read(chunk))!=-1) {if(out.size()+count>2*1024*1024) throw invalidResponse(); out.write(chunk,0,count);}
                return new JSONObject(out.toString("UTF-8"));
            }
        } catch(SocketTimeoutException e) {throw new ApiException(0,"API timed out."+networkHint()+" Verify server state before retrying a write.");}
        catch(IOException e) {throw new ApiException(0,"Cannot reach the API."+networkHint()+" Verify server state before retrying a write.");}
        catch(JSONException e) {throw invalidResponse();}
        finally {if(connection!=null) connection.disconnect();}
    }
    private static ApiException invalidResponse() {return new ApiException(200,"Unexpected API response format. Check the documented schema and server state.");}
}
