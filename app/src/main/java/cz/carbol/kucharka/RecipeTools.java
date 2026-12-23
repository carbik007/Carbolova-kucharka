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
    public static final String[] UNITS={"g","dkg","kg","ml","dl","l"};
    private static final double[] FACTORS={1,10,1000,1,100,1000};
    public static double convert(double amount,int from,int to){
        if(from<0||to<0||from>=UNITS.length||to>=UNITS.length||(from<3)!=(to<3)||!Double.isFinite(amount)||amount<0)throw new IllegalArgumentException("Neslučitelné jednotky");
        return amount*FACTORS[from]/FACTORS[to];
    }
}
