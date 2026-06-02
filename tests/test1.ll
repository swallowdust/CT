; ModuleID = 'module'
source_filename = "module"

define i32 @main() {
entry:
  %a = alloca i32, align 4
  store i32* %a, i32 10, align 8
  %b = alloca i32, align 4
  store i32* %b, i32 3, align 8
  %sum = alloca i32, align 4
  %a1 = load i32, i32* %a, align 4
  %b1 = load i32, i32* %b, align 4
  %0 = add i32 %a1, %b1
  store i32* %sum, i32 %0, align 8
  %diff = alloca i32, align 4
  %a11 = load i32, i32* %a, align 4
  %b12 = load i32, i32* %b, align 4
  %1 = sub i32 %a11, %b12
  store i32* %diff, i32 %1, align 8
  %prod = alloca i32, align 4
  %a13 = load i32, i32* %a, align 4
  %b14 = load i32, i32* %b, align 4
  %2 = mul i32 %a13, %b14
  store i32* %prod, i32 %2, align 8
  %quot = alloca i32, align 4
  %a15 = load i32, i32* %a, align 4
  %b16 = load i32, i32* %b, align 4
  %3 = sdiv i32 %a15, %b16
  store i32* %quot, i32 %3, align 8
  %rem = alloca i32, align 4
  %a17 = load i32, i32* %a, align 4
  %b18 = load i32, i32* %b, align 4
  %4 = srem i32 %a17, %b18
  store i32* %rem, i32 %4, align 8
  %neg = alloca i32, align 4
  %a19 = load i32, i32* %a, align 4
  %5 = sub i32 0, %a19
  store i32* %neg, i32 %5, align 8
  %not_a = alloca i32, align 4
  %a110 = load i32, i32* %a, align 4
  %6 = icmp eq i32 %a110, 0
  %7 = zext i1 %6 to i32
  store i32* %not_a, i32 %7, align 8
  store i32* %a, i32 20, align 8
  %a111 = load i32, i32* %a, align 4
  %8 = add i32 %a111, 5
  store i32* %b, i32 %8, align 8
  %c = alloca i32, align 4
  store i32* %c, i32 0, align 8
  %a112 = load i32, i32* %a, align 4
  %b113 = load i32, i32* %b, align 4
  %9 = add i32 %a112, %b113
  store i32* %c, i32 %9, align 8
}
