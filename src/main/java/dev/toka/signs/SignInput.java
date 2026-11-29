package dev.toka.signs;

import java.util.Arrays;

/** Four-line creation syntax; business providers still validate referenced codes. Returns a message key (lang file) or null when valid. */
final class SignInput {
    private SignInput(){}
    static String validate(int type,String[] lines){return validate(type,lines,1);}
    /** @param codeLines how many lines after the first belong to the code of this type, 1 to 3 */
    static String validate(int type,String[] lines,int codeLines){
        if(lines==null||lines.length!=4)return "err.input.fourLines";
        for(String line:lines)if(line==null||line.length()>8192)return "err.input.badFormat";
        for(int i=1+codeLines;i<4;i++)if(!lines[i].isBlank())return "err.input.leaveBlank34";
        if(type==33||type==41)return lines[1].isBlank()?null:"err.input.leaveBlank2";
        return lines[1].isBlank()?"err.input.needCode":null;
    }
    /** The code of a sign: line 2, or for a type with more lines those joined with commas, blank ones at the end left out. */
    static String code(String[] lines,int codeLines){
        if(codeLines<=1)return lines[1];
        var parts=Arrays.stream(lines,1,1+codeLines).map(String::strip).toArray(String[]::new);
        int end=parts.length;
        while(end>1&&parts[end-1].isEmpty())end--;
        return String.join(",",Arrays.copyOf(parts,end));
    }
}
