include Makefile.git

export CLASSPATH := $(ANTLRPATH):$(subst $(eval) ,:,$(LLVM_JARS))
DOMAINNAME = oj.compilers.cpl.icu
ANTLR = java -jar /usr/local/lib/antlr-*-complete.jar -listener -visitor -long-messages
LLVM_JARS := /usr/local/lib/llvm-13.0.1-1.5.7.jar \
             /usr/local/lib/llvm-platform-13.0.1-1.5.7.jar \
             /usr/local/lib/javacpp-1.5.7.jar \
             /usr/local/lib/llvm4j-0.1.2-SNAPSHOT.jar \
             /usr/local/lib/kotlin-stdlib-1.9.0.jar \
             /usr/local/lib/llvm-13.0.1-1.5.7-linux-x86_64.jar \
             /usr/local/lib/javacpp-1.5.7-linux-x86_64.jar
JAVAC = javac -g
JAVA = java

PFILE = $(shell find . -name "SysYParser.g4")
LFILE = $(shell find . -name "SysYLexer.g4")
SFILE = $(shell find . -name "SysY.g4")
JAVAFILE = $(shell find . -name "*.java")
ANTLRPATH = $(shell find /usr/local/lib -name "antlr-*-complete.jar")

# 关键修改：创建LLVM_CLASSPATH变量
LLVM_CLASSPATH := $(ANTLRPATH):$(subst $(eval) ,:,$(LLVM_JARS))

compile: antlr
	$(call git_commit,"make")
	mkdir -p classes
	$(JAVAC) -classpath $(LLVM_CLASSPATH) $(JAVAFILE) -d classes

run: compile
	java -classpath ./classes:$(LLVM_CLASSPATH) Main $(FILEPATH) $(OUTPATH)

antlr: $(SFILE)
	$(ANTLR) $(SFILE)

test: compile
	$(call git_commit, "test")
	nohup java -classpath ./classes:$(LLVM_CLASSPATH) Main ./tests/test1.sy output.ll &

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

.PHONY: compile antlr test run clean submit
