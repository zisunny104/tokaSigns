package dev.toka.signs;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** The types of function signs. A type is the word on the first line of its sign. */
final class SignTypeSelector {
    /** The types tokaSigns runs itself. */
    private static final Set<String> OWN=Set.of("status","scroll");
    /** The words the types of other plugins are written with, aliases included. */
    private static final Map<String,String> WORDS=new TreeMap<>();
    private SignTypeSelector(){}
    static void learn(String word,String type){WORDS.put(word,type);}
    static void forget(){WORDS.clear();}
    /** Every type known now, in order; for Tab completion, the set window and the status page. */
    static Set<String> types(){var types=new TreeSet<>(OWN);types.addAll(WORDS.values());return types;}
    /** The type a first line stands for, or null. */
    static String word(String word){
        String lower=word.toLowerCase(Locale.ROOT);
        return OWN.contains(lower)?lower:WORDS.get(lower);
    }
    static boolean own(String type){return OWN.contains(type);}
    static boolean builtIn(String word){return word.equals("all")||OWN.contains(word);}
    /** The type named, or null for all. */
    static String parse(String value){
        if(value.equalsIgnoreCase("all"))return null;
        String type=word(value);
        if(type!=null)return type;
        var more=new StringBuilder();
        for(String added:WORDS.keySet())more.append(Main.tr("err.ex.badTypeMore",added));
        throw new IllegalArgumentException(Main.tr("err.ex.badType",more));
    }
}
