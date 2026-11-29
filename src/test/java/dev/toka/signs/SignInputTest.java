package dev.toka.signs;
import org.junit.Test;
import static org.junit.Assert.*;
public class SignInputTest {
    @org.junit.Test public void aTypeMayTakeMoreLines(){
        String[] lines={"train","3","","loop"};
        org.junit.Assert.assertNull(SignInput.validate(51,lines,3));
        org.junit.Assert.assertEquals("3,,loop",SignInput.code(lines,3));
        org.junit.Assert.assertEquals("3",SignInput.code(new String[]{"train","3","",""},3));
        org.junit.Assert.assertEquals("err.input.leaveBlank34",SignInput.validate(51,lines,1));
    }

 @Test public void fourLineSyntaxDoesNotDiscardUserText(){
  assertNull(SignInput.validate(11,new String[]{"tpp","spawn","",""}));
  assertNotNull(SignInput.validate(11,new String[]{"tpp","","",""}));
  assertNotNull(SignInput.validate(11,new String[]{"tpp","spawn","不要遺失",""}));
  assertNull(SignInput.validate(41,new String[]{"status","","",""}));
  assertNotNull(SignInput.validate(41,new String[]{"status","unexpected","",""}));
 }
}
