grammar SysY;

// 词法规则
Int: 'int';
Void: 'void';
Const: 'const';
If: 'if';
Else: 'else';
While: 'while';
Break: 'break';
Continue: 'continue';
Return: 'return';

Add: '+';
Sub: '-';
Mul: '*';
Div: '/';
Mod: '%';

Assign: '=';
Eq: '==';
Neq: '!=';
Lt: '<';
Gt: '>';
Le: '<=';
Ge: '>=';

And: '&&';
Or: '||';
Not: '!';

Lparen: '(';
Rparen: ')';
Lbracket: '[';
Rbracket: ']';
Lbrace: '{';
Rbrace: '}';

Comma: ',';
Semicolon: ';';

Ident: [a-zA-Z_][a-zA-Z_0-9]*;

// 数字字面量
IntConst: DecimalConst | OctalConst | HexConst;

fragment DecimalConst: [1-9][0-9]* | '0';
fragment OctalConst: '0'[0-7]+;
fragment HexConst: '0'[xX][0-9a-fA-F]+;

// 空白字符和注释
Whitespace: [ \t\r\n]+ -> skip;
LineComment: '//' ~[\r\n]* -> skip;
BlockComment: '/*' .*? '*/' -> skip;

// 语法规则
compUnit: (decl | funcDef)* EOF;

decl: constDecl | varDecl;

constDecl: Const bType constDef (Comma constDef)* Semicolon;

bType: Int;

constDef: Ident (Lbracket constExp Rbracket)* Assign constInitVal;

constInitVal: constExp | Lbrace (constInitVal (Comma constInitVal)*)? Rbrace;

varDecl: bType varDef (Comma varDef)* Semicolon;

varDef: Ident (Lbracket constExp Rbracket)* (Assign initVal)?;

initVal: exp | Lbrace (initVal (Comma initVal)*)? Rbrace;

funcDef: funcType Ident Lparen funcFParams? Rparen block;

funcType: Void | bType;

funcFParams: funcFParam (Comma funcFParam)*;

funcFParam: bType Ident (Lbracket Rbracket (Lbracket constExp Rbracket)*)?;

block: Lbrace blockItem* Rbrace;

blockItem: decl | stmt;

stmt: lVal Assign exp Semicolon
    | (exp)? Semicolon
    | block
    | ifStmt
    | whileStmt
    | breakStmt Semicolon
    | continueStmt Semicolon
    | returnStmt Semicolon;

ifStmt: If Lparen exp Rparen stmt (Else stmt)?;

whileStmt: While Lparen exp Rparen stmt;

breakStmt: Break;

continueStmt: Continue;

returnStmt: Return (exp)?;

exp: addExp;

constExp: addExp;

lVal: Ident (Lbracket exp Rbracket)*;

primaryExp: Lparen exp Rparen | lVal | number;

number: IntConst;

unaryExp: primaryExp
        | Ident Lparen funcRParams? Rparen
        | unaryOp unaryExp;

unaryOp: Add | Sub | Not;

funcRParams: exp (Comma exp)*;

mulExp: unaryExp
      | mulExp (Mul | Div | Mod) unaryExp;

addExp: mulExp
      | addExp (Add | Sub) mulExp;

relExp: addExp
      | relExp (Lt | Gt | Le | Ge) addExp;

eqExp: relExp
     | eqExp (Eq | Neq) relExp;

lAndExp: eqExp
       | lAndExp And eqExp;

lOrExp: lAndExp
      | lOrExp Or lAndExp;
