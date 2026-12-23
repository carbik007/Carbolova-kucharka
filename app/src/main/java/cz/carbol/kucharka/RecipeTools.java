package cz.carbol.kucharka;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.*;
import java.util.Locale;

public final class RecipeTools {
    private RecipeTools() {}
    private static final String NUM="(?:\\d+\\s+\\d+/\\d+|\\d+/\\d+|\\d+(?:[.,]\\d+)?(?:\\s*[¼½¾⅓⅔⅛⅜⅝⅞])?|[¼½¾⅓⅔⅛⅜⅝⅞])";
    private static final Pattern LEADING=Pattern.compile("^(\\s*[-•]?\\s*)("+NUM+")(?:\\s*([-–])\\s*("+NUM+"))?(?=\\s|[a-zA-Zá-žÁ-Ž]|$)(.*)$");
    public static double number(String value) {
        String s=value.trim().replace(',','.');
        String symbols="¼½¾⅓⅔⅛⅜⅝⅞";
        double[] fractions={.25,.5,.75,1.0/3,2.0/3,.125,.375,.625,.875};
        if(!s.isEmpty()){
            int i=symbols.indexOf(s.charAt(s.length()-1));
            if(i>=0){String prefix=s.substring(0,s.length()-1).trim();return (prefix.isEmpty()?0:Double.parseDouble(prefix))+fractions[i];}
        }
        if(s.contains("/")){
            String[] parts=s.split("\\s+");String[] ratio=parts[parts.length-1].split("/");
            double denominator=Double.parseDouble(ratio[1]);if(denominator==0)throw new NumberFormatException();
            return (parts.length>1?Double.parseDouble(parts[0]):0)+Double.parseDouble(ratio[0])/denominator;
        }
        return Double.parseDouble(s);
    }
    public static String format(double x){
        if(!Double.isFinite(x))throw new NumberFormatException();
        return BigDecimal.valueOf(x).setScale(4,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.',',');
    }
    public static String scale(String text,double factor){
        if(!Double.isFinite(factor)||factor<=0)return text;
        String[] parts=text.split("\\r?\\n",-1);
        for(int i=0;i<parts.length;i++){
            Matcher m=LEADING.matcher(parts[i]);
            if(!m.matches())continue;
            try{
                double a=number(m.group(2))*factor;
                String newVal=format(a);
                if(m.group(4)!=null)newVal+=m.group(3)+format(number(m.group(4))*factor);
                String rest=m.group(5);
                parts[i]=m.group(1)+newVal+rest;
            }catch(RuntimeException ignored){}
        }
        return String.join("\n",parts);
    }
    public static final String[] UNIT_CATEGORIES={"Hmotnost (váha)","Objem","Teplota","Čas","Délka"};
    public static final String[][] CATEGORY_UNITS={
        {"mg","g","dkg","kg","oz (unce)","lb (libra)"},
        {"ml","cl","dl","l","čajová lžička (5 ml)","polévková lžíce (15 ml)","hrnek (250 ml)","US cup (236,588 ml)","fl oz (US)"},
        {"°C","°F","K"},
        {"s","min","h","den"},
        {"mm","cm","m","in (palec)"}
    };
    public static final String[] CATEGORY_NOTES={
        "Hmotnost a objem nelze obecně zaměňovat – záleží na hustotě suroviny.",
        "Lžičky, lžíce a hrnky jsou odměrky s uvedeným objemem. Domácí nádobí se může lišit.",
        "Převod teploty trouby mezi stupni Celsia, Fahrenheita a kelviny.",
        "Převod doby přípravy a vaření.",
        "Například rozměry pečicích forem."
    };
    private static final double[][] CATEGORY_FACTORS={
        {.001,1,10,1000,28.349523125,453.59237},
        {1,10,100,1000,5,15,250,236.5882365,29.5735295625},
        {1,1,1},
        {1,60,3600,86400},
        {1,10,1000,25.4}
    };
    public static double convertCategory(double amount,int category,int from,int to){
        if(category<0||category>=CATEGORY_UNITS.length||from<0||to<0||from>=CATEGORY_UNITS[category].length||to>=CATEGORY_UNITS[category].length||!Double.isFinite(amount))throw new IllegalArgumentException();
        if(category==2){
            double c=from==0?amount:from==1?(amount-32)*5/9:amount-273.15;
            if(c< -273.150000001)throw new IllegalArgumentException("Teplota pod absolutní nulou");
            return to==0?c:to==1?c*9/5+32:Math.max(0,c+273.15);
        }
        if(amount<0)throw new IllegalArgumentException();
        double result=amount*CATEGORY_FACTORS[category][from]/CATEGORY_FACTORS[category][to];
        if(!Double.isFinite(result))throw new IllegalArgumentException();
        return result;
    }
    public static String formatConversion(double n){
        if(!Double.isFinite(n))throw new IllegalArgumentException();
        return BigDecimal.valueOf(n).round(new java.math.MathContext(10,RoundingMode.HALF_UP)).stripTrailingZeros().toPlainString().replace('.',',');
    }
    // Preserve the original conversion API for existing callers and tests.
    public static final String[] UNITS={"g","dkg","kg","ml","dl","l"};
    private static final double[] FACTORS={1,10,1000,1,100,1000};
    public static double convert(double amount,int from,int to){
        if(from<0||to<0||from>=UNITS.length||to>=UNITS.length||(from<3)!=(to<3)||!Double.isFinite(amount)||amount<0)throw new IllegalArgumentException("Neslučitelné jednotky");
        return amount*FACTORS[from]/FACTORS[to];
    }
}
