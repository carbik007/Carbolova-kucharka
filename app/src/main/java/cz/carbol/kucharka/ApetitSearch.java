package cz.carbol.kucharka;
import java.net.URLEncoder;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;

/** External, explicitly selected search of publicly indexed Apetit recipe pages. */
final class ApetitSearch {
    static String first(String inventory){
        for(String item:inventory.split("[,;\\r\\n]+"))if(!item.trim().isEmpty())return item.trim();
        return "";
    }
    static String url(String inventory){
        ArrayList<String> items=new ArrayList<>();
        for(String item:inventory.split("[,;\\r\\n]+"))if(!item.trim().isEmpty())items.add(item.trim());
        String query="site:apetitonline.cz/recept "+String.join(" ",items);
        if(query.length()>350)query=query.substring(0,350);
        try{return "https://www.google.com/search?q="+URLEncoder.encode(query,"UTF-8");}catch(UnsupportedEncodingException impossible){throw new AssertionError(impossible);}
    }
}
