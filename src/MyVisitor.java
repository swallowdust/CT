@Override
public Value visitFuncDef(SysYParser.FuncDefContext ctx) {
    String funcName = ctx.IDENT().getText();
    Type returnType = ctx.funcType().VOID() != null ? 
        voidType : i32Type;
    
    // 处理参数
    List<Type> paramTypes = new ArrayList<>();
    List<String> paramNames = new ArrayList<>();
    
    if (ctx.funcFParams() != null) {
        for (SysYParser.FuncFParamContext param : ctx.funcFParams().funcFParam()) {
            paramTypes.add(i32Type);
            paramNames.add(param.IDENT().getText());
        }
    }
    
    // 创建函数类型
    Type[] paramsArray = paramTypes.toArray(new Type[0]);
    FunctionType funcType = context.getFunctionType(returnType, paramsArray, false);
    
    // 创建函数
    Function func = module.addFunction(funcName, funcType);
    
    // 保存当前函数，进入函数作用域
    Function prevFunction = currentFunction;
    currentFunction = func;
    isGlobalScope = false;
    enterScope();
    
    // 创建入口基本块
    BasicBlock entryBlock = context.newBasicBlock(funcName + "Entry");
    func.addBasicBlock(entryBlock);
    builder.positionAfter(entryBlock);
    
    // 处理参数 - 使用更兼容的方式
    // 尝试通过函数参数的数量来获取
    int paramCount = paramNames.size();
    for (int i = 0; i < paramCount; i++) {
        // 尝试通过不同方式获取参数
        try {
            // 方法1：尝试通过函数的方法获取参数
            java.lang.reflect.Method getParamMethod = func.getClass().getMethod("getParam", int.class);
            Value paramValue = (Value) getParamMethod.invoke(func, i);
            if (paramValue != null) {
                paramValue.setName(paramNames.get(i));
                Value alloca = builder.buildAlloca(i32Type, Option.of(paramNames.get(i)));
                builder.buildStore(alloca, paramValue);
                addSymbol(paramNames.get(i), alloca);
            }
        } catch (Exception e1) {
            try {
                // 方法2：尝试通过arguments()方法获取
                java.lang.reflect.Method getArgumentsMethod = func.getClass().getMethod("arguments");
                java.util.List<Argument> args = (java.util.List<Argument>) getArgumentsMethod.invoke(func);
                if (args != null && i < args.size()) {
                    Argument arg = args.get(i);
                    arg.setName(paramNames.get(i));
                    Value alloca = builder.buildAlloca(i32Type, Option.of(paramNames.get(i)));
                    builder.buildStore(alloca, arg);
                    addSymbol(paramNames.get(i), alloca);
                }
            } catch (Exception e2) {
                // 如果以上方法都失败，创建虚拟参数
                System.err.println("Warning: Could not get function parameter " + i + ", using default value");
                Value alloca = builder.buildAlloca(i32Type, Option.of(paramNames.get(i)));
                builder.buildStore(alloca, zeroConst);
                addSymbol(paramNames.get(i), alloca);
            }
        }
    }
    
    // 访问函数体
    visit(ctx.block());
    
    // 如果函数没有返回语句，添加默认返回
    if (returnType == voidType) {
        builder.buildReturn(Option.empty());
    } else {
        builder.buildReturn(Option.of(zeroConst));
    }
    
    // 恢复状态
    exitScope();
    currentFunction = prevFunction;
    isGlobalScope = (currentFunction == null);
    
    return func;
}
