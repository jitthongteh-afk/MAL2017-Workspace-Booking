package org.json;
import java.util.*;
/** In-memory test double only. */
public class JSONArray {
    private static final Map<String,List<JSONObject>> cache=new HashMap<>();
    private final List<JSONObject> items=new ArrayList<>();
    public JSONArray(){}
    public JSONArray(String source){items.addAll(cache.getOrDefault(source,Collections.emptyList()));}
    public JSONArray put(JSONObject item){items.add(item);return this;}
    public int length(){return items.size();}
    public JSONObject getJSONObject(int index){return items.get(index);}
    @Override public String toString(){String k=UUID.randomUUID().toString();cache.put(k,new ArrayList<>(items));return k;}
}
