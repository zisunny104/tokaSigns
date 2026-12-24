package dev.toka.signs;
import org.junit.Test;
import static org.junit.Assert.*;
public class SignInputTest {
    @org.junit.Test public void aTypeMayTakeMoreLines(){
        String[] lines={"cart","3","","loop"};
        org.junit.Assert.assertNull(SignInput.validate("cart",lines,3));
        org.junit.Assert.assertEquals("3,,loop",SignInput.code(lines,3));
        org.junit.Assert.assertEquals("3",SignInput.code(new String[]{"train","3","",""},3));
        org.junit.Assert.assertEquals("err.input.leaveBlank34",SignInput.validate("cart",lines,1));
    }

 @Test public void fourLineSyntaxDoesNotDiscardUserText(){
  assertNull(SignInput.validate("tpp",new String[]{"tpp","spawn","",""}));
  assertNotNull(SignInput.validate("tpp",new String[]{"tpp","","",""}));
  assertNotNull(SignInput.validate("tpp",new String[]{"tpp","spawn","不要遺失",""}));
  assertNull(SignInput.validate("status",new String[]{"status","","",""},0));
  assertNotNull(SignInput.validate("status",new String[]{"status","unexpected","",""},0));
 }
}
