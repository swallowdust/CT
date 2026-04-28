import org.antlr.v4.runtime.tree.*;
import org.antlr.v4.runtime.*;
import org.llvm4j.llvm4j.*;
import org.llvm4j.optional.Option;
import java.util.*;

public class IRVisitor extends SysYParserBaseVisitor<Value> {
    private IRGenerator generator;
    private Value lastValue; // 最后计算的值
    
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
                paramTypes.add(LLVMUtils.i32); // 只支持int类型参数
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
            String varName = varDef.IDENT().getText();
            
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
                    // 未初始化，设为0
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
        return LLVMUtils.zero; // 数组初始化暂不处理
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
        return expr;
    }
    
    @Override
    public Value visitExpStmt(SysYParser.ExpStmtContext ctx) {
        if (ctx.exp() != null) {
            return visit(ctx.exp());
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
        return retValue;
    }
    
    @Override
    public Value visitIfStmt(SysYParser.IfStmtContext ctx) {
        Value cond = visitCond(ctx.cond());
        Value condBool = generator.createBinaryOp(6, cond, LLVMUtils.zero, 
            Option.of("cond_bool")); // != 0
        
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
                Value condBool = generator.createBinaryOp(6, cond, LLVMUtils.zero, 
                    Option.of("while_cond"));
                lastValue = condBool;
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
    
    @Override
    public Value visitLVal(SysYParser.LValContext ctx) {
        String varName = ctx.IDENT().getText();
        Value varPtr = generator.getSymbolTable().lookup(varName);
        
        if (varPtr == null) {
            // 变量未定义，创建默认值
            varPtr = generator.createLocalVariable(varName, LLVMUtils.i32, false);
            generator.storeValue(varPtr, LLVMUtils.zero);
        }
        
        return varPtr;
    }
    
    @Override
    public Value visitPrimaryExp(SysYParser.PrimaryExpContext ctx) {
        if (ctx.exp() != null) {
            return visit(ctx.exp());
        } else if (ctx.lVal() != null) {
            Value ptr = visitLVal(ctx.lVal());
            return generator.loadValue(ptr, Option.of(ctx.lVal().IDENT().getText()));
        } else if (ctx.INT_CONST() != null) {
            int value = LLVMUtils.getIntValue(ctx.INT_CONST().getText());
            return LLVMUtils.i32.getConstant(value, false);
        }
        
        return LLVMUtils.zero;
    }
    
    @Override
    public Value visitUnaryExp(SysYParser.UnaryExpContext ctx) {
        if (ctx.primaryExp() != null) {
            return visit(ctx.primaryExp());
        } else if (ctx.funcCall() != null) {
            return visit(ctx.funcCall());
        } else if (ctx.unaryOp() != null) {
            Value operand = visit(ctx.unaryExp());
            
            int opType = 0;
            if (ctx.unaryOp().PLUS() != null) opType = 1;
            else if (ctx.unaryOp().MINUS() != null) opType = 2;
            else if (ctx.unaryOp().NOT() != null) opType = 3;
            
            Value result = generator.createUnaryOp(opType, operand, 
                Option.of("unary_op"));
            lastValue = result;
            return result;
        }
        
        return LLVMUtils.zero;
    }
    
    @Override
    public Value visitFuncCall(SysYParser.FuncCallContext ctx) {
        String funcName = ctx.IDENT().getText();
        Function func = LLVMUtils.module.getFunction(funcName).orElse(null);
        
        if (func == null) {
            // 函数未定义
            return LLVMUtils.zero;
        }
        
        List<Value> args = new ArrayList<>();
        if (ctx.funcRParams() != null) {
            for (SysYParser.ExpContext exp : ctx.funcRParams().exp()) {
                args.add(visit(exp));
            }
        }
        
        Value result = generator.createCall(func, args, Option.of("call_" + funcName));
        lastValue = result;
        return result;
    }
    
    @Override
    public Value visitMulExp(SysYParser.MulExpContext ctx) {
        if (ctx.mulExp() == null) {
            return visit(ctx.unaryExp());
        }
        
        Value left = visit(ctx.mulExp());
        Value right = visit(ctx.unaryExp());
        
        int opType = 0;
        if (ctx.MUL() != null) opType = 3;
        else if (ctx.DIV() != null) opType = 4;
        else if (ctx.MOD() != null) opType = 5;
        
        Value result = generator.createBinaryOp(opType, left, right, 
            Option.of("mul_op"));
        lastValue = result;
        return result;
    }
    
    @Override
    public Value visitAddExp(SysYParser.AddExpContext ctx) {
        if (ctx.addExp() == null) {
            return visit(ctx.mulExp());
        }
        
        Value left = visit(ctx.addExp());
        Value right = visit(ctx.mulExp());
        
        int opType = ctx.PLUS() != null ? 1 : 2;
        Value result = generator.createBinaryOp(opType, left, right, 
            Option.of("add_op"));
        lastValue = result;
        return result;
    }
    
    @Override
    public Value visitRelExp(SysYParser.RelExpContext ctx) {
        if (ctx.relExp() == null) {
            return visit(ctx.addExp());
        }
        
        Value left = visit(ctx.relExp());
        Value right = visit(ctx.addExp());
        
        int opType = 0;
        if (ctx.LT() != null) opType = 8;
        else if (ctx.GT() != null) opType = 9;
        else if (ctx.LE() != null) opType = 10;
        else if (ctx.GE() != null) opType = 11;
        
        Value cmp = generator.createBinaryOp(opType, left, right, 
            Option.of("rel_cmp"));
        Value result = generator.createBinaryOp(6, cmp, LLVMUtils.falseVal, 
            Option.of("rel_bool"));
        lastValue = result;
        return result;
    }
    
    @Override
    public Value visitEqExp(SysYParser.EqExpContext ctx) {
        if (ctx.eqExp() == null) {
            return visit(ctx.relExp());
        }
        
        Value left = visit(ctx.eqExp());
        Value right = visit(ctx.relExp());
        
        int opType = ctx.EQ() != null ? 6 : 7;
        Value cmp = generator.createBinaryOp(opType, left, right, 
            Option.of("eq_cmp"));
        Value result = generator.createBinaryOp(6, cmp, LLVMUtils.falseVal, 
            Option.of("eq_bool"));
        lastValue = result;
        return result;
    }
    
    @Override
    public Value visitLAndExp(SysYParser.LAndExpContext ctx) {
        // 短路AND实现
        if (ctx.lAndExp() == null) {
            return visit(ctx.eqExp());
        }
        
        // 简化实现：非短路版本
        Value left = visit(ctx.lAndExp());
        Value right = visit(ctx.eqExp());
        
        Value leftBool = generator.createBinaryOp(6, left, LLVMUtils.zero, 
            Option.empty());
        Value rightBool = generator.createBinaryOp(6, right, LLVMUtils.zero, 
            Option.empty());
        Value andResult = generator.createBinaryOp(12, leftBool, rightBool, 
            Option.of("and_op"));
        lastValue = andResult;
        return andResult;
    }
    
    @Override
    public Value visitLOrExp(SysYParser.LOrExpContext ctx) {
        // 短路OR实现
        if (ctx.lOrExp() == null) {
            return visit(ctx.lAndExp());
        }
        
        // 简化实现：非短路版本
        Value left = visit(ctx.lOrExp());
        Value right = visit(ctx.lAndExp());
        
        Value leftBool = generator.createBinaryOp(6, left, LLVMUtils.zero, 
            Option.empty());
        Value rightBool = generator.createBinaryOp(6, right, LLVMUtils.zero, 
            Option.empty());
        Value orResult = generator.createBinaryOp(13, leftBool, rightBool, 
            Option.of("or_op"));
        lastValue = orResult;
        return orResult;
    }
    
    @Override
    public Value visitConstExp(SysYParser.ConstExpContext ctx) {
        return visit(ctx.addExp());
    }
    
    @Override
    public Value visitCond(SysYParser.CondContext ctx) {
        return visit(ctx.lOrExp());
    }
    
    @Override
    public Value visitExp(SysYParser.ExpContext ctx) {
        return visit(ctx.addExp());
    }
}
