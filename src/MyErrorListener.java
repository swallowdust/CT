import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.misc.Interval;

public class MyErrorListener extends BaseErrorListener {
    private boolean hasError = false;
    
    @Override
    public void syntaxError(Recognizer<?, ?> recognizer,
                            Object offendingSymbol,
                            int line,
                            int charPositionInLine,
                            String msg,
                            RecognitionException e) {
        hasError = true;
        

        String errorText = "";
        if (offendingSymbol instanceof Token) {
            errorText = ((Token)offendingSymbol).getText();
        } else if (e != null && e.getOffendingToken() != null) {
            errorText = e.getOffendingToken().getText();
        } else {

            Lexer lexer = (Lexer)recognizer;
            CharStream input = lexer.getInputStream();
            int start = input.index();
            int stop = start;
            errorText = input.getText(Interval.of(start, stop));
        }
        

        System.err.println("Error type A at Line " + line + ": Mysterious character \"" + errorText + "\".");
    }
    
    public boolean hasError() {
        return hasError;
    }
    
    public void printLexerErrorInformation() {

    }
}
