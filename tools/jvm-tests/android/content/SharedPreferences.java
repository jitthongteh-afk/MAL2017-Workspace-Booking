package android.content;
import java.util.*;
/** JVM-only test double: no Android persistence verification. */
public class SharedPreferences {
    private final Map<String,Object> data=new HashMap<>();
    public boolean getBoolean(String k,boolean d){return (Boolean)data.getOrDefault(k,d);}
    public int getInt(String k,int d){return (Integer)data.getOrDefault(k,d);}
    public String getString(String k,String d){return (String)data.getOrDefault(k,d);}
    public Editor edit(){return new Editor();}
    public final class Editor {
        public Editor putBoolean(String k,boolean v){data.put(k,v);return this;}
        public Editor putInt(String k,int v){data.put(k,v);return this;}
        public Editor putString(String k,String v){data.put(k,v);return this;}
        public Editor clear(){data.clear();return this;}
        public void apply(){}
    }
}
