import java.util.ArrayList;
import java.util.List;

public class ErrorReporter {
    private List<String> errors = new ArrayList<>();
    private boolean hasErrors = false;
    
    public void reportError(int errorType, int line, String message) {
        errors.add(String.format("Error type %d at Line %d: %s.",
            errorType, line, message));
        hasErrors = true;
    }
    
    public void printErrors() {
        if (errors.isEmpty()) {
            System.err.println("No semantic errors in the program!");
        } else {
            for (String error : errors) {
                System.err.println(error);
            }
        }
    }
    
    public boolean hasErrors() {
        return hasErrors;
    }
    
    public List<String> getErrors() {
        return errors;
    }
}
