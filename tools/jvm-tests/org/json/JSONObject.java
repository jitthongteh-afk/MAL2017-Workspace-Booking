package org.json;
import java.util.*;
/** Minimal test double; not a real JSON implementation. */
public class JSONObject {
    private final Map<String,Object> data=new HashMap<>();
    public JSONObject put(String k,Object v){data.put(k,v);return this;}
    public String getString(String k){return (String)data.get(k);}
    public boolean optBoolean(String k,boolean d){return (Boolean)data.getOrDefault(k,d);}
    public String optString(String k,String d){return (String)data.getOrDefault(k,d);}
}
