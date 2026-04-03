public static void main(String[] args) throws IOException {
    if (args.length < 1) {
        System.err.println("input path is required");
        return;
    }
    
    String source = args[0];
    CharStream input = CharStreams.fromFileName(source);
    SysYLexer sysYLexer = new SysYLexer(input);
    

    MyErrorListener myErrorListener = new MyErrorListener();
    sysYLexer.removeErrorListeners();
    sysYLexer.addErrorListener(myErrorListener);
    

    List<? extends Token> myTokens = sysYLexer.getAllTokens();
    

    if (!myErrorListener.hasError()) {
        for (Token t : myTokens) {
            printSysYTokenInformation(t);
        }
    }
}
