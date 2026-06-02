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
FILEPATH = ./tests/test1.sysy
OUTPUT_PATH = ./tests/test1.ll

# 自动查找文件
PFILE = $(shell find . -name "SysYParser.g4")
LFILE = $(shell find . -name "SysYLexer.g4")
# 只查找src目录下的Java文件，排除antlr生成的临时目录
JAVAFILE = $(shell find src -name "*.java" ! -path "src/.antlr/*" ! -path "src/src/*")
ANTLRPATH = $(shell find /usr/local/lib -name "antlr-*-complete.jar")

# 所有jar包
JARS = $(ANTLR_JAR):$(LLVM4J_JAR):$(LLVM_JAR):$(LLVM_PLATFORM_JAR):$(JAVACPP_JAR):$(KOTLIN_JAR):$(JAVACPP_PLATFORM_JAR):$(LLVM_PLATFORM_SPECIFIC_JAR)

antlr: $(LFILE) $(PFILE) 
	$(ANTLR) $(PFILE) $(LFILE)

compile: antlr
	$(call git_commit,"make")
	mkdir -p classes
	$(JAVAC) -classpath $(ANTLR_JAR):$(LLVM4J_JAR):$(LLVM_JAR):$(LLVM_PLATFORM_JAR):$(JAVACPP_JAR):$(KOTLIN_JAR):$(JAVACPP_PLATFORM_JAR):$(LLVM_PLATFORM_SPECIFIC_JAR) $(JAVAFILE) -d classes

run: compile
	java -classpath ./classes:$(ANTLR_JAR):$(LLVM4J_JAR):$(LLVM_JAR):$(LLVM_PLATFORM_JAR):$(JAVACPP_JAR):$(KOTLIN_JAR):$(JAVACPP_PLATFORM_JAR):$(LLVM_PLATFORM_SPECIFIC_JAR) Main $(FILEPATH)

test: compile
	$(call git_commit, "test")
	nohup java -classpath ./classes:$(ANTLR_JAR):$(LLVM4J_JAR):$(LLVM_JAR):$(LLVM_PLATFORM_JAR):$(JAVACPP_JAR):$(KOTLIN_JAR):$(JAVACPP_PLATFORM_JAR):$(LLVM_PLATFORM_SPECIFIC_JAR) Main ./tests/test1.sysy & ./out/test1.ll


clean:
	rm -f src/*.tokens
	rm -f src/*.interp
	rm -f src/SysYLexer.java src/SysYParser.java src/SysYParserBaseListener.java src/SysYParserBaseVisitor.java src/SysYParserListener.java src/SysYParserVisitor.java
	rm -rf classes
	rm -rf out
	rm -rf src/.antlr


submit: clean
	git gc
	bash submit.sh


.PHONY: compile antlr test run run-opt clean submit check-jars
