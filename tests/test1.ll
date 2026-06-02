; ModuleID = 'module'
source_filename = "module"

define i32 @main() {
entry:
  %0 = alloca i32, align 4
  store i32 10, i32* %0, align 4
  %1 = alloca i32, align 4
  store i32 3, i32* %1, align 4
  %2 = alloca i32, align 4
  %3 = load i32, i32* %0, align 4
  %4 = load i32, i32* %1, align 4
  %5 = add i32 %3, %4
  store i32 %5, i32* %2, align 4
  %6 = alloca i32, align 4
  %7 = load i32, i32* %0, align 4
  %8 = load i32, i32* %1, align 4
  %9 = sub i32 %7, %8
  store i32 %9, i32* %6, align 4
  %10 = alloca i32, align 4
  %11 = load i32, i32* %0, align 4
  %12 = load i32, i32* %1, align 4
  %13 = mul i32 %11, %12
  store i32 %13, i32* %10, align 4
  %14 = alloca i32, align 4
  %15 = load i32, i32* %0, align 4
  %16 = load i32, i32* %1, align 4
  %17 = sdiv i32 %15, %16
  store i32 %17, i32* %14, align 4
  %18 = alloca i32, align 4
  %19 = load i32, i32* %0, align 4
  %20 = load i32, i32* %1, align 4
  %21 = srem i32 %19, %20
  store i32 %21, i32* %18, align 4
  %22 = alloca i32, align 4
  %23 = load i32, i32* %0, align 4
  %24 = sub i32 0, %23
  store i32 %24, i32* %22, align 4
  %25 = alloca i32, align 4
  %26 = load i32, i32* %0, align 4
  %27 = icmp eq i32 %26, 0
  %28 = zext i1 %27 to i32
  store i32 %28, i32* %25, align 4
  %29 = load i32, i32* %2, align 4
  ret i32 %29
}
