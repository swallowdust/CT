include Makefile.git

# Java相关设置
export JAVA_HOME=$(shell dirname $$(dirname $$(readlink -f $$(which java))) 2>/dev/null || echo /usr/lib/jvm/default-java)
export CLASSPATH=/usr/local/lib/antlr-*-complete.jar

DOMAINNAME = oj.compilers.cpl.icu
ANTLR = java -jar /usr/local/lib/antlr-*-complete.jar -listener -visitor -long-messages

# 依赖库路径
ANTLR_JAR = /usr/local/lib/antlr-4.9.1-complete.jar
LLVM4J_JAR = /usr/local/lib/llvm4j-0.1.2-SNAPSHOT.jar
LLVM_JAR = /usr/local/lib/llvm-13.0.1-1.5.7.jar
LLVM_PLATFORM_JAR = /usr/local/lib/llvm-platform-13.0.1-1.5.7.jar
JAVACPP_JAR = /usr/local/lib/javacpp-1.5.7.jar
KOTLIN_JAR = /usr/local/lib/kotlin-stdlib-1.9.0.jar
JAVACPP_PLATFORM_JAR = /usr/local/lib/javacpp-1.5.7-linux-x86_64.jar
LLVM_PLATFORM_SPECIFIC_JAR = /usr/local/lib/llvm-13.0.1-1.5.7-linux-x86_64.jar

JAVAC = javac -g -Xlint:unchecked
JAVA = java
FILEPATH = /home/ubuntu/BY_LAB/Lab/tests/test1.sysy
OUTPUT_PATH = /home/ubuntu/BY_LAB/Lab/tests/test1.ll

# 自动查找文件
PFILE = $(shell find . -name "SysYParser.g4")
LFILE = $(shell find . -name "SysYLexer.g4")
JAVAFILE = $(shell find . -name "*.java" ! -path "./classes/*")
ANTLRPATH = $(shell find /usr/local/lib -name "antlr-*-complete.jar")

# 所有jar包
JARS := $(ANTLR_JAR):$(LLVM4J_JAR):$(LLVM_JAR):$(LLVM_PLATFORM_JAR):$(JAVACPP_JAR):$(KOTLIN_JAR):$(JAVACPP_PLATFORM_JAR):$(LLVM_PLATFORM_SPECIFIC_JAR)

# 主目标
compile: antlr
	$(call git_commit,"make")
	mkdir -p classes
	$(JAVAC) -cp "$(JARS):." $(JAVAFILE) -d classes

# 带优化运行
run-opt: compile
	$(JAVA) -cp "./classes:$(JARS)" Main $(FILEPATH) $(OUTPUT_PATH)

# 普通运行
run: compile
	$(JAVA) -cp "./classes:$(ANTLR_JAR)" Main $(FILEPATH) $(OUTPUT_PATH)

# 生成antlr文件
antlr: $(LFILE) $(PFILE) 
	$(ANTLR) -o src $(PFILE) $(LFILE)
	# 移动生成的文件到src目录
	@mv src/*.java src/*.tokens src/*.interp src/ 2>/dev/null || true

# 测试
test: compile
	$(call git_commit, "test")
	$(JAVA) -cp "./classes:$(ANTLR_JAR)" Main ./tests/test1.sysy ./tests/test1.ll

# 清理
clean:
	rm -f src/*.tokens src/*.interp
	rm -f src/SysYLexer.java src/SysYParser.java src/SysYParserBaseListener.java src/SysYParserBaseVisitor.java src/SysYParserListener.java src/SysYParserVisitor.java
	rm -rf classes
	rm -rf out
	rm -rf src/.antlr
	rm -f *.ll

# 提交
submit: clean
	git gc
	bash submit.sh

.PHONY: compile antlr test run run-opt clean submit
