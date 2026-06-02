parser grammar SysYParser;

options {
    tokenVocab = SysYLexer;
}

program : compUnit ;

compUnit : (funcDef | decl)+ EOF ;

decl : constDecl | varDecl ;

constDecl : CONST bType constDef (COMMA constDef)* SEMICOLON ;

bType : INT;

constDef : IDENT (L_BRACKT constExp R_BRACKT)* ASSIGN constInitVal ;

constInitVal : constExp
             | L_BRACE (constInitVal (COMMA constInitVal)*)? R_BRACE
             ;

varDecl : bType varDef (COMMA varDef)* SEMICOLON ;

varDef : IDENT (L_BRACKT constExp R_BRACKT)*
       | IDENT (L_BRACKT constExp R_BRACKT)* ASSIGN initVal
       ;

initVal : exp
        | L_BRACE (initVal (COMMA initVal)* )? R_BRACE
        ;

funcDef : funcType IDENT L_PAREN (funcFParams)? R_PAREN block ;

funcType : VOID | INT ;

funcFParams : funcFParam (COMMA funcFParam)* ;

funcFParam : bType IDENT (L_BRACKT R_BRACKT (L_BRACKT exp R_BRACKT)* )? ;

block : L_BRACE (blockItem)* R_BRACE ;

blockItem : decl | stmt ;

stmt : lVal ASSIGN exp SEMICOLON # AssignStmt
     | exp? SEMICOLON # ExpStmt
     | block # BlockStmt
     | IF L_PAREN cond R_PAREN stmt (ELSE stmt)? # IfStmt
     | WHILE L_PAREN cond R_PAREN stmt # WhileStmt
     | BREAK SEMICOLON # BreakStmt
     | CONTINUE SEMICOLON # ContinueStmt
     | RETURN exp? SEMICOLON # ReturnStmt
     ;

exp : L_PAREN exp R_PAREN # ParenExp
    | lVal # Lval
    | number # Num
    | IDENT L_PAREN funcRParams? R_PAREN # FunctionCall
    | unaryOp exp # PlusMinusNot
    | exp (MUL | DIV | MOD) exp # MulDivMod
    | exp (PLUS | MINUS) exp # AddSub
    ;

cond : exp # CondExp
     | cond (LT | GT | LE | GE) cond # LtGtLeGe
     | cond (EQ | NEQ) cond # EqNeq
     | cond AND cond # And
     | cond OR cond # Or
     ;

lVal : IDENT (L_BRACKT exp R_BRACKT)* ;

number : INTEGR_CONST ;

unaryOp : PLUS
        | MINUS
        | NOT
        ;

funcRParams : param (COMMA param)* ;

param : exp ;

constExp : exp ;





