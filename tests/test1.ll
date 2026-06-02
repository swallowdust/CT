; ModuleID = 'module'
source_filename = "module"

define i32 @main() {
entry:
  %a = alloca i32, align 4
  store i32 10, i32* %a, align 4
  %b = alloca i32, align 4
  store i32 3, i32* %b, align 4
  %sum = alloca i32, align 4
  %a1 = load i32, i32* %a, align 4
  %b1 = load i32, i32* %b, align 4
  %0 = add i32 %a1, %b1
  store i32 %0, i32* %sum, align 4
  %diff = alloca i32, align 4
  %a11 = load i32, i32* %a, align 4
  %b12 = load i32, i32* %b, align 4
  %1 = sub i32 %a11, %b12
  store i32 %1, i32* %diff, align 4
  %prod = alloca i32, align 4
  %a13 = load i32, i32* %a, align 4
  %b14 = load i32, i32* %b, align 4
  %2 = mul i32 %a13, %b14
  store i32 %2, i32* %prod, align 4
  %quot = alloca i32, align 4
  %a15 = load i32, i32* %a, align 4
  %b16 = load i32, i32* %b, align 4
  %3 = sdiv i32 %a15, %b16
  store i32 %3, i32* %quot, align 4
  %rem = alloca i32, align 4
  %a17 = load i32, i32* %a, align 4
  %b18 = load i32, i32* %b, align 4
  %4 = srem i32 %a17, %b18
  store i32 %4, i32* %rem, align 4
  %neg = alloca i32, align 4
  %a19 = load i32, i32* %a, align 4
  %5 = sub i32 0, %a19
  store i32 %5, i32* %neg, align 4
  %not_a = alloca i32, align 4
  %a110 = load i32, i32* %a, align 4
  %6 = icmp eq i32 %a110, 0
  %7 = zext i1 %6 to i32
  store i32 %7, i32* %not_a, align 4
  store i32* %a, i32 20, align 8
  %a111 = load i32, i32* %a, align 4
  %8 = add i32 %a111, 5
  store i32* %b, i32 %8, align 8
  %c = alloca i32, align 4
  store i32 0, i32* %c, align 4
  %a112 = load i32, i32* %a, align 4
  %b113 = load i32, i32* %b, align 4
  %9 = add i32 %a112, %b113
  store i32* %c, i32 %9, align 8
}
