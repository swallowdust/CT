import org.antlr.v4.runtime.tree.*;
import org.antlr.v4.runtime.*;
import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;
import java.util.*;

public class IRVisitor extends SysYParserBaseVisitor<Value> {
    private IRGenerator generator;
    
    public IRVisitor(IRGenerator generator) {
        this.generator = generator;
    }
    
    @Override
    public Value visitCompUnit(SysYParser.CompUnitContext ctx) {
        // 先处理全局声明
        for (SysYParser.DeclContext decl : ctx.decl()) {
            visit(decl);
        }
        
        // 再处理函数定义
        for (SysYParser.FuncDefContext funcDef : ctx.funcDef()) {
            visit(funcDef);
        }
        
        return null;
    }
    
    @Override
    public Value visitFuncDef(SysYParser.FuncDefContext ctx) {
        String funcName = ctx.IDENT().getText();
        Type returnType = ctx.funcType().VOID() != null ? 
            LLVMUtils.voidType : LLVMUtils.i32;
        
        // 处理参数
        List<Type> paramTypes = new ArrayList<>();
        List<String> paramNames = new ArrayList<>();
        
        if (ctx.funcFParams() != null) {
            for (SysYParser.FuncFParamContext param : ctx.funcFParams().funcFParam()) {
                paramTypes.add(LLVMUtils.i32);
                paramNames.add(param.IDENT().getText());
            }
        }
        
        // 创建函数
        generator.createFunction(funcName, returnType, paramTypes, paramNames, 
            returnType.equals(LLVMUtils.voidType));
        
        // 处理函数体
        visit(ctx.block());
        
        // 结束函数
        generator.endFunction();
        
        return null;
    }
    
    @Override
    public Value visitVarDecl(SysYParser.VarDeclContext ctx) {
        boolean isConst = ctx.getParent() instanceof SysYParser.ConstDeclContext;
        
        for (SysYParser.VarDefContext varDef : ctx.varDef()) {
            // 修复：通过遍历子节点获取IDENT
            String varName = null;
            for (int i = 0; i < varDef.getChildCount(); i++) {
                ParseTree child = varDef.getChild(i);
                if (child instanceof TerminalNode) {
                    TerminalNode node = (TerminalNode) child;
                    if (node.getSymbol().getType() == SysYLexer.IDENT) {
                        varName = node.getText();
                        break;
                    }
                }
            }
            
            if (varName == null) continue;
            
            // 检查是否是全局变量
            boolean isGlobal = generator.getCurrentFunction() == null;
            
            if (isGlobal) {
                // 全局变量
                Value initValue = null;
                if (varDef instanceof SysYParser.VarDefInitContext) {
                    SysYParser.VarDefInitContext initCtx = (SysYParser.VarDefInitContext) varDef;
                    initValue = visitInitVal(initCtx.initVal());
                }
                
                generator.createGlobalVariable(varName, LLVMUtils.i32, isConst, initValue);
            } else {
                // 局部变量
                Value alloca = generator.createLocalVariable(varName, LLVMUtils.i32, isConst);
                
                if (varDef instanceof SysYParser.VarDefInitContext) {
                    SysYParser.VarDefInitContext initCtx = (SysYParser.VarDefInitContext) varDef;
                    Value initValue = visitInitVal(initCtx.initVal());
                    generator.storeValue(alloca, initValue);
                } else {
                    generator.storeValue(alloca, LLVMUtils.zero);
                }
            }
        }
        
        return null;
    }
    
    @Override
    public Value visitInitVal(SysYParser.InitValContext ctx) {
        if (ctx.exp() != null) {
            return visit(ctx.exp());
        }
        return LLVMUtils.zero;
    }
    
    @Override
    public Value visitBlock(SysYParser.BlockContext ctx) {
        generator.getSymbolTable().enterScope();
        
        for (SysYParser.BlockItemContext item : ctx.blockItem()) {
            visit(item);
        }
        
        generator.getSymbolTable().exitScope();
        return null;
    }
    
    @Override
    public Value visitAssignStmt(SysYParser.AssignStmtContext ctx) {
        Value lval = visitLVal(ctx.lVal());
        Value expr = visit(ctx.exp());
        
        generator.storeValue(lval, expr);
        generator.setLastValue(expr);
        return expr;
    }
    
    @Override
    public Value visitExpStmt(SysYParser.ExpStmtContext ctx) {
        if (ctx.exp() != null) {
            Value result = visit(ctx.exp());
            generator.setLastValue(result);
            return result;
        }
        return null;
    }
    
    @Override
    public Value visitReturnStmt(SysYParser.ReturnStmtContext ctx) {
        Value retValue = null;
        if (ctx.exp() != null) {
            retValue = visit(ctx.exp());
        }
        
        generator.createReturn(retValue);
        generator.setLastValue(retValue);
        return retValue;
    }
    
    @Override
    public Value visitIfStmt(SysYParser.IfStmtContext ctx) {
        Value cond = visitCond(ctx.cond());
        
        // 确保条件值是i1类型
        Value condBool = generator.createBinaryOp(7, cond, LLVMUtils.zero, 
            Option.of("cond_bool"));
        
        generator.createIfElse(condBool, 
            () -> visit(ctx.stmt(0)),
            ctx.stmt().size() > 1 ? () -> visit(ctx.stmt(1)) : null);
        
        return null;
    }
    
    @Override
    public Value visitWhileStmt(SysYParser.WhileStmtContext ctx) {
        generator.createWhileLoop(
            () -> {
                Value cond = visitCond(ctx.cond());
                Value condBool = generator.createBinaryOp(7, cond, LLVMUtils.zero, 
                    Option.of("while_cond"));
                generator.setLastValue(condBool);
            },
            () -> visit(ctx.stmt())
        );
        
        return null;
    }
    
    @Override
    public Value visitBreakStmt(SysYParser.BreakStmtContext ctx) {
        generator.createBreak();
        return null;
    }
    
    @Override
    public Value visitContinueStmt(SysYParser.ContinueStmtContext ctx) {
        generator.createContinue();
        return null;
    }
    
    public Value visitLVal(SysYParser.LValContext ctx) {
        String varName = ctx.IDENT().getText();
        Value varPtr = generator.getSymbolTable().lookup(varName);
        
        if (varPtr == null) {
            varPtr = generator.createLocalVariable(varName, LLVMUtils.i32, false);
            generator.storeValue(varPtr, LLVMUtils.zero);
        }
        
        return varPtr;
    }
    
    // 处理基本表达式
    public Value visitPrimaryExp(SysYParser.PrimaryExpContext ctx) {
        if (ctx.exp() != null) {
            return visit(ctx.exp());
        } else if (ctx.lVal() != null) {
            Value ptr = visitLVal(ctx.lVal());
            Value loaded = generator.loadValue(ptr, Option.of(ctx.lVal().IDENT().getText()));
            generator.setLastValue(loaded);
            return loaded;
        } else if (ctx.INT_CONST() != null) {
            int value = LLVMUtils.getIntValue(ctx.INT_CONST().getText());
            Value constant = LLVMUtils.i32.getConstant(value, false);
            generator.setLastValue(constant);
            return constant;
        }
        
        generator.setLastValue(LLVMUtils.zero);
        return LLVMUtils.zero;
    }
    
    // 处理函数调用
    public Value visitFuncCall(SysYParser.FuncCallContext ctx) {
        String funcName = ctx.IDENT().getText();
        Option<Function> funcOption = LLVMUtils.module.getFunction(funcName);
        Function func = null;
        
        if (funcOption.isSome()) {
            func = funcOption.unwrap();
        }
        
        if (func == null) {
            generator.setLastValue(LLVMUtils.zero);
            return LLVMUtils.zero;
        }
        
        List<Value> args = new ArrayList<>();
        if (ctx.funcRParams() != null) {
            for (SysYParser.ExpContext exp : ctx.funcRParams().exp()) {
                args.add(visit(exp));
            }
        }
        
        Value result = generator.createCall(func, args, Option.of("call_" + funcName));
        generator.setLastValue(result);
        return result;
    }
    
    // 处理一元表达式
    public Value visitUnaryExpr(SysYParser.UnaryExprContext ctx) {
        Value operand = visit(ctx.unaryExp());
        
        int opType = 0;
        String op = ctx.getChild(0).getText();
        if (op.equals("+")) opType = 1;
        else if (op.equals("-")) opType = 2;
        else if (op.equals("!")) opType = 3;
        
        Value result = generator.createUnaryOp(opType, operand, Option.of("unary_op"));
        generator.setLastValue(result);
        return result;
    }
    
    // 处理基本表达式（一元表达式的分支）
    public Value visitPrimaryExpr(SysYParser.PrimaryExprContext ctx) {
        return visit(ctx.primaryExp());
    }
    
    // 处理一元到乘法的转换
    public Value visitUnaryToMul(SysYParser.UnaryToMulContext ctx) {
        return visit(ctx.unaryExp());
    }
    
    // 处理乘法表达式
    public Value visitMulExpr(SysYParser.MulExprContext ctx) {
        Value left = visit(ctx.getChild(0));
        Value right = visit(ctx.getChild(2));
        
        int opType = 0;
        String op = ctx.getChild(1).getText();
        if (op.equals("*")) opType = 3;
        else if (op.equals("/")) opType = 4;
        else if (op.equals("%")) opType = 5;
        
        Value result = generator.createBinaryOp(opType, left, right, Option.of("mul_op"));
        generator.setLastValue(result);
        return result;
    }
    
    // 处理乘法到加法的转换
    public Value visitMulToAdd(SysYParser.MulToAddContext ctx) {
        return visit(ctx.mulExp());
    }
    
    // 处理加法表达式
    public Value visitAddExpr(SysYParser.AddExprContext ctx) {
        Value left = visit(ctx.getChild(0));
        Value right = visit(ctx.getChild(2));
        
        int opType = ctx.getChild(1).getText().equals("+") ? 1 : 2;
        Value result = generator.createBinaryOp(opType, left, right, Option.of("add_op"));
        generator.setLastValue(result);
        return result;
    }
    
    // 处理加法到关系的转换
    public Value visitAddToRel(SysYParser.AddToRelContext ctx) {
        return visit(ctx.addExp());
    }
    
    // 处理关系表达式
    public Value visitRelExpr(SysYParser.RelExprContext ctx) {
        Value left = visit(ctx.getChild(0));
        Value right = visit(ctx.getChild(2));
        
        int opType = 0;
        String op = ctx.getChild(1).getText();
        if (op.equals("<")) opType = 8;
        else if (op.equals(">")) opType = 9;
        else if (op.equals("<=")) opType = 10;
        else if (op.equals(">=")) opType = 11;
        
        Value result = generator.createBinaryOp(opType, left, right, Option.of("rel_op"));
        generator.setLastValue(result);
        return result;
    }
    
    // 处理关系到相等性的转换
    public Value visitRelToEq(SysYParser.RelToEqContext ctx) {
        return visit(ctx.relExp());
    }
    
    // 处理相等性表达式
    public Value visitEqExpr(SysYParser.EqExprContext ctx) {
        Value left = visit(ctx.getChild(0));
        Value right = visit(ctx.getChild(2));
        
        int opType = ctx.getChild(1).getText().equals("==") ? 6 : 7;
        Value result = generator.createBinaryOp(opType, left, right, Option.of("eq_op"));
        generator.setLastValue(result);
        return result;
    }
    
    // 处理相等性到逻辑与的转换
    public Value visitEqToLAnd(SysYParser.EqToLAndContext ctx) {
        return visit(ctx.eqExp());
    }
    
    // 处理逻辑与表达式
    public Value visitLAndExpr(SysYParser.LAndExprContext ctx) {
        Value left = visit(ctx.getChild(0));
        Value right = visit(ctx.getChild(2));
        
        Value result = generator.createBinaryOp(12, left, right, Option.of("and_op"));
        generator.setLastValue(result);
        return result;
    }
    
    // 处理逻辑与到逻辑或的转换
    public Value visitLAndToLOr(SysYParser.LAndToLOrContext ctx) {
        return visit(ctx.lAndExp());
    }
    
    // 处理逻辑或表达式
    public Value visitLOrExpr(SysYParser.LOrExprContext ctx) {
        Value left = visit(ctx.getChild(0));
        Value right = visit(ctx.getChild(2));
        
        Value result = generator.createBinaryOp(13, left, right, Option.of("or_op"));
        generator.setLastValue(result);
        return result;
    }
    
    // 常量表达式
    public Value visitConstExp(SysYParser.ConstExpContext ctx) {
        return visit(ctx.addExp());
    }
    
    // 条件表达式
    public Value visitCond(SysYParser.CondContext ctx) {
        return visit(ctx.lOrExp());
    }
    
    // 表达式
    public Value visitExp(SysYParser.ExpContext ctx) {
        return visit(ctx.addExp());
    }
    
    public Value visitConstInitVal(SysYParser.ConstInitValContext ctx) {
        if (ctx.constExp() != null) {
            return visit(ctx.constExp());
        }
        return LLVMUtils.zero;
    }
}
