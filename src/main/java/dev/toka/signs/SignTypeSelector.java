package dev.toka.signs;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** CLI aliases for the functional sign types understood by the legacy sign system. */
final class SignTypeSelector {
    private static final Map<String,Integer> TYPES=Map.ofEntries(
        Map.entry("tpr",10),Map.entry("tpp",11),Map.entry("tpl",12),Map.entry("tps",13),
        Map.entry("pay",21),Map.entry("b",31),Map.entry("buy",31),Map.entry("s",32),
        Map.entry("sell",32),Map.entry("item",33),Map.entry("status",41),Map.entry("scroll",42),Map.entry("cart",51),Map.entry("household",61)
    );
    /** Canonical word of each type, by id; used for Tab completion and the set window. */
    static final Map<Integer,String> NAMES=new java.util.TreeMap<>(Map.ofEntries(Map.entry(10,"tpr"),Map.entry(11,"tpp"),Map.entry(12,"tpl"),Map.entry(13,"tps"),Map.entry(21,"pay"),Map.entry(31,"buy"),Map.entry(32,"sell"),Map.entry(33,"item"),Map.entry(41,"status"),Map.entry(42,"scroll"),Map.entry(51,"cart"),Map.entry(61,"household")));
    /** The words of the kinds other plugins added, see {@link SignKinds}. */
    private static final Map<String,Integer> ADDED=new java.util.TreeMap<>();
    private static final Set<Integer> IDS=Set.copyOf(TYPES.values());
    private SignTypeSelector(){}
    static void learn(String word,int type){ADDED.put(word,type);NAMES.put(type,word);}
    static void forget(){ADDED.values().forEach(NAMES::remove);ADDED.clear();}
    /** The type of a word another plugin added, or null. */
    static Integer added(String word){return ADDED.get(word.toLowerCase(Locale.ROOT));}
    static boolean builtIn(String word){return word.equals("all")||TYPES.containsKey(word);}
    private static IllegalArgumentException badType(){
        var more=new StringBuilder();
        for(String word:ADDED.keySet())more.append(Main.tr("err.ex.badTypeMore",word));
        return new IllegalArgumentException(Main.tr("err.ex.badType",more));
    }
    static Integer parse(String value){
        if(value.equalsIgnoreCase("all"))return null;
        Integer type=TYPES.get(value.toLowerCase(Locale.ROOT));
        if(type==null)type=added(value);
        if(type!=null)return type;
        try{type=Integer.valueOf(value);}catch(NumberFormatException ignored){throw badType();}
        if(!IDS.contains(type)&&!ADDED.containsValue(type))throw badType();
        return type;
    }
}