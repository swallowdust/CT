parser grammar SysYParser;

options {
    tokenVocab = SysYLexer;
}

@header {
import org.antlr.v4.runtime.tree.*;
}

@members {
@Override
public <T> T visit(ParseTree tree) {
    return super.visit(tree);
}
}

tokens {
    Ident, L_BRACKT, R_BRACKT, Number,
    ADD, SUB, MUL, DIV, MOD,
    EQ, NEQ, LT, GT, LE, GE,
    AND, OR, NOT
}

/* 编译单元 */
compUnit
    : (decl | funcDef)* EOF
    ;

/* 声明 */
decl
    : constDecl
    | varDecl
    ;

/* 常量声明 */
constDecl
    : CONST bType constDef (COMMA constDef)* SEMICOLON
    ;

/* 基本类型 */
bType
    : INT
    ;

/* 常量定义 */
constDef
    : Ident (L_BRACKT constExp R_BRACKT)* ASSIGN constInitVal
    ;

/* 常量初值 */
constInitVal
    : constExp
    | L_BRACE (constInitVal (COMMA constInitVal)*)? R_BRACE
    ;

/* 变量声明 */
varDecl
    : bType varDef (COMMA varDef)* SEMICOLON
    ;

/* 变量定义 */
varDef
    : Ident (L_BRACKT constExp R_BRACKT)*                          # varDefNoInit
    | Ident (L_BRACKT constExp R_BRACKT)* ASSIGN initVal          # varDefInit
    ;

/* 变量初值 */
initVal
    : exp
    | L_BRACE (initVal (COMMA initVal)*)? R_BRACE
    ;

/* 函数定义 */
funcDef
    : funcType Ident L_PAREN funcFParams? R_PAREN block
    ;

/* 函数类型 */
funcType
    : VOID
    | INT
    ;

/* 函数形参表 */
funcFParams
    : funcFParam (COMMA funcFParam)*
    ;

/* 函数形参 */
funcFParam
    : bType Ident (L_BRACKT R_BRACKT (L_BRACKT exp R_BRACKT)*)?
    ;

/* 语句块 */
block
    : L_BRACE blockItem* R_BRACE
    ;

/* 语句块项 */
blockItem
    : decl
    | stmt
    ;

/* 语句 */
stmt
    : lVal ASSIGN exp SEMICOLON                                   # assignStmt
    | (exp)? SEMICOLON                                            # expStmt
    | block                                                       # blockStmt
    | IF L_PAREN cond R_PAREN stmt (ELSE stmt)?                   # ifStmt
    | WHILE L_PAREN cond R_PAREN stmt                             # whileStmt
    | BREAK SEMICOLON                                             # breakStmt
    | CONTINUE SEMICOLON                                          # continueStmt
    | RETURN (exp)? SEMICOLON                                     # returnStmt
    ;

/* 表达式 */
exp
    : addExp
    ;

/* 条件表达式 */
cond
    : lOrExp
    ;

/* 左值表达式 */
lVal
    : Ident (L_BRACKT exp R_BRACKT)*
    ;

/* 基本表达式 */
primaryExp
    : L_PAREN exp R_PAREN
    | lVal
    | Number
    ;

/* 一元表达式 */
unaryExp
    : primaryExp                                                  # primaryExpr
    | Ident L_PAREN funcRParams? R_PAREN                          # funcCall
    | unaryOp unaryExp                                            # unaryExpr
    ;

/* 单目运算符 */
unaryOp
    : ADD
    | SUB
    | NOT
    ;

/* 函数实参表 */
funcRParams
    : exp (COMMA exp)*
    ;

/* 乘除模表达式 */
mulExp
    : unaryExp                                                    # unaryToMul
    | mulExp (MUL | DIV | MOD) unaryExp                           # mulExpr
    ;

/* 加减表达式 */
addExp
    : mulExp                                                      # mulToAdd
    | addExp (ADD | SUB) mulExp                                   # addExpr
    ;

/* 关系表达式 */
relExp
    : addExp                                                      # addToRel
    | relExp (LT | GT | LE | GE) addExp                           # relExpr
    ;

/* 相等性表达式 */
eqExp
    : relExp                                                      # relToEq
    | eqExp (EQ | NEQ) relExp                                     # eqExpr
    ;

/* 逻辑与表达式 */
lAndExp
    : eqExp                                                       # eqToLAnd
    | lAndExp AND eqExp                                           # lAndExpr
    ;

/* 逻辑或表达式 */
lOrExp
    : lAndExp                                                     # lAndToLOr
    | lOrExp OR lAndExp                                           # lOrExpr
    ;

/* 常量表达式 */
constExp
    : addExp
    ;
    

