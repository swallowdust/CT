; ModuleID = 'module'
source_filename = "module"

define i32 @main() {
entry:
  %x = alloca i32, align 4
  store i32 5, i32* %x, align 4
  %y = alloca i32, align 4
  store i32 10, i32* %y, align 4
  %z = alloca i32, align 4
  store i32 0, i32* %z, align 4
  %x1 = load i32, i32* %x, align 4
  %y1 = load i32, i32* %y, align 4
  %0 = icmp slt i32 %x1, %y1
  br i1 %0, label %if.then, label %if.else

if.then:                                          ; preds = %entry
  store i32 2, i32* %z, align 4
  br label %if.merge

if.else:                                          ; preds = %entry
  store i32 3, i32* %z, align 4
  br label %if.merge

if.merge:                                         ; preds = %if.else, %if.then
  %z1 = load i32, i32* %z, align 4
  ret i32 %z1
}
