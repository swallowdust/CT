; ModuleID = 'module'
source_filename = "module"

define i32 @main() {
entry:
  %i = alloca i32, align 4
  store i32 0, i32* %i, align 4
  %sum = alloca i32, align 4
  store i32 0, i32* %sum, align 4
  %break_count = alloca i32, align 4
  store i32 0, i32* %break_count, align 4
  %continue_count = alloca i32, align 4
  store i32 0, i32* %continue_count, align 4
  %basic_sum = alloca i32, align 4
  store i32 0, i32* %basic_sum, align 4
  %j = alloca i32, align 4
  store i32 0, i32* %j, align 4
  br label %while.cond

while.cond:                                       ; preds = %while.body, %entry
  %j1 = load i32, i32* %j, align 4
  %0 = icmp slt i32 %j1, 5
  br i1 %0, label %while.body, label %while.merge

while.body:                                       ; preds = %while.cond
  %basic_sum1 = load i32, i32* %basic_sum, align 4
  %j11 = load i32, i32* %j, align 4
  %1 = add i32 %basic_sum1, %j11
  store i32 %1, i32* %basic_sum, align 4
  %j12 = load i32, i32* %j, align 4
  %2 = add i32 %j12, 1
  store i32 %2, i32* %j, align 4
  br label %while.cond

while.merge:                                      ; preds = %while.cond
  %k = alloca i32, align 4
  store i32 0, i32* %k, align 4
  %break_sum = alloca i32, align 4
  store i32 0, i32* %break_sum, align 4
  br label %while.cond3

while.cond3:                                      ; preds = %if.merge, %while.merge
  br i1 1, label %while.body4, label %while.merge5

while.body4:                                      ; preds = %while.cond3
  %break_sum1 = load i32, i32* %break_sum, align 4
  %k1 = load i32, i32* %k, align 4
  %3 = add i32 %break_sum1, %k1
  store i32 %3, i32* %break_sum, align 4
  %k16 = load i32, i32* %k, align 4
  %4 = add i32 %k16, 1
  store i32 %4, i32* %k, align 4
  %k17 = load i32, i32* %k, align 4
  %5 = icmp sgt i32 %k17, 5
  br i1 %5, label %if.then, label %if.merge

while.merge5:                                     ; preds = %if.then, %while.cond3
  %m = alloca i32, align 4
  store i32 0, i32* %m, align 4
  %continue_sum = alloca i32, align 4
  store i32 0, i32* %continue_sum, align 4
  br label %while.cond8

if.then:                                          ; preds = %while.body4
  br label %while.merge5
  br label %if.merge

if.merge:                                         ; preds = %if.then, %while.body4
  br label %while.cond3

while.cond8:                                      ; preds = %if.merge13, %if.then12, %while.merge5
  %m1 = load i32, i32* %m, align 4
  %6 = icmp slt i32 %m1, 10
  br i1 %6, label %while.body9, label %while.merge10

while.body9:                                      ; preds = %while.cond8
  %m111 = load i32, i32* %m, align 4
  %7 = add i32 %m111, 1
  store i32 %7, i32* %m, align 4
  %m114 = load i32, i32* %m, align 4
  %8 = srem i32 %m114, 2
  %9 = icmp eq i32 %8, 0
  br i1 %9, label %if.then12, label %if.merge13

while.merge10:                                    ; preds = %while.cond8
  %n = alloca i32, align 4
  store i32 0, i32* %n, align 4
  %nested_sum = alloca i32, align 4
  store i32 0, i32* %nested_sum, align 4
  br label %while.cond16

if.then12:                                        ; preds = %while.body9
  %continue_count1 = load i32, i32* %continue_count, align 4
  %10 = add i32 %continue_count1, 1
  store i32 %10, i32* %continue_count, align 4
  br label %while.cond8
  br label %if.merge13

if.merge13:                                       ; preds = %if.then12, %while.body9
  %continue_sum1 = load i32, i32* %continue_sum, align 4
  %m115 = load i32, i32* %m, align 4
  %11 = add i32 %continue_sum1, %m115
  store i32 %11, i32* %continue_sum, align 4
  br label %while.cond8

while.cond16:                                     ; preds = %if.merge24, %if.then23, %while.merge10
  %n1 = load i32, i32* %n, align 4
  %12 = icmp slt i32 %n1, 20
  br i1 %12, label %while.body17, label %while.merge18

while.body17:                                     ; preds = %while.cond16
  %n119 = load i32, i32* %n, align 4
  %13 = add i32 %n119, 1
  store i32 %13, i32* %n, align 4
  %n122 = load i32, i32* %n, align 4
  %14 = icmp sgt i32 %n122, 15
  br i1 %14, label %if.then20, label %if.merge21

while.merge18:                                    ; preds = %if.then20, %while.cond16
  %p = alloca i32, align 4
  store i32 0, i32* %p, align 4
  %complex_sum = alloca i32, align 4
  store i32 0, i32* %complex_sum, align 4
  %loop_count = alloca i32, align 4
  store i32 0, i32* %loop_count, align 4
  br label %while.cond27

if.then20:                                        ; preds = %while.body17
  %break_count1 = load i32, i32* %break_count, align 4
  %15 = add i32 %break_count1, 1
  store i32 %15, i32* %break_count, align 4
  br label %while.merge18
  br label %if.merge21

if.merge21:                                       ; preds = %if.then20, %while.body17
  %n125 = load i32, i32* %n, align 4
  %16 = srem i32 %n125, 3
  %17 = icmp eq i32 %16, 0
  br i1 %17, label %if.then23, label %if.merge24

if.then23:                                        ; preds = %if.merge21
  br label %while.cond16
  br label %if.merge24

if.merge24:                                       ; preds = %if.then23, %if.merge21
  %nested_sum1 = load i32, i32* %nested_sum, align 4
  %n126 = load i32, i32* %n, align 4
  %18 = add i32 %nested_sum1, %n126
  store i32 %18, i32* %nested_sum, align 4
  br label %while.cond16

while.cond27:                                     ; preds = %if.merge32, %while.merge18
  %p1 = load i32, i32* %p, align 4
  %19 = icmp slt i32 %p1, 10
  br i1 %19, label %while.body28, label %while.merge29

while.body28:                                     ; preds = %while.cond27
  %p130 = load i32, i32* %p, align 4
  %20 = add i32 %p130, 1
  store i32 %20, i32* %p, align 4
  %loop_count1 = load i32, i32* %loop_count, align 4
  %21 = add i32 %loop_count1, 1
  store i32 %21, i32* %loop_count, align 4
  %p133 = load i32, i32* %p, align 4
  %22 = icmp sgt i32 %p133, 6
  br i1 %22, label %if.then31, label %if.merge32

while.merge29:                                    ; preds = %if.then34, %while.cond27
  %q = alloca i32, align 4
  store i32 0, i32* %q, align 4
  %multi_continue_sum = alloca i32, align 4
  store i32 0, i32* %multi_continue_sum, align 4
  %skip_count = alloca i32, align 4
  store i32 0, i32* %skip_count, align 4
  br label %while.cond39

if.then31:                                        ; preds = %while.body28
  %complex_sum1 = load i32, i32* %complex_sum, align 4
  %23 = icmp sgt i32 %complex_sum1, 20
  br i1 %23, label %if.then34, label %if.merge35

if.merge32:                                       ; preds = %if.merge35, %while.body28
  %complex_sum137 = load i32, i32* %complex_sum, align 4
  %p138 = load i32, i32* %p, align 4
  %24 = add i32 %complex_sum137, %p138
  store i32 %24, i32* %complex_sum, align 4
  br label %while.cond27

if.then34:                                        ; preds = %if.then31
  %break_count136 = load i32, i32* %break_count, align 4
  %25 = add i32 %break_count136, 1
  store i32 %25, i32* %break_count, align 4
  br label %while.merge29
  br label %if.merge35

if.merge35:                                       ; preds = %if.then34, %if.then31
  br label %if.merge32

while.cond39:                                     ; preds = %if.merge47, %if.then46, %if.then43, %while.merge29
  %q1 = load i32, i32* %q, align 4
  %26 = icmp slt i32 %q1, 8
  br i1 %26, label %while.body40, label %while.merge41

while.body40:                                     ; preds = %while.cond39
  %q142 = load i32, i32* %q, align 4
  %27 = add i32 %q142, 1
  store i32 %27, i32* %q, align 4
  %q145 = load i32, i32* %q, align 4
  %28 = icmp eq i32 %q145, 3
  br i1 %28, label %if.then43, label %if.merge44

while.merge41:                                    ; preds = %while.cond39
  %infinite_loop_result = alloca i32, align 4
  store i32 0, i32* %infinite_loop_result, align 4
  %counter = alloca i32, align 4
  store i32 0, i32* %counter, align 4
  br label %while.cond51

if.then43:                                        ; preds = %while.body40
  %skip_count1 = load i32, i32* %skip_count, align 4
  %29 = add i32 %skip_count1, 1
  store i32 %29, i32* %skip_count, align 4
  br label %while.cond39
  br label %if.merge44

if.merge44:                                       ; preds = %if.then43, %while.body40
  %q148 = load i32, i32* %q, align 4
  %30 = icmp eq i32 %q148, 6
  br i1 %30, label %if.then46, label %if.merge47

if.then46:                                        ; preds = %if.merge44
  %skip_count149 = load i32, i32* %skip_count, align 4
  %31 = add i32 %skip_count149, 1
  store i32 %31, i32* %skip_count, align 4
  br label %while.cond39
  br label %if.merge47

if.merge47:                                       ; preds = %if.then46, %if.merge44
  %multi_continue_sum1 = load i32, i32* %multi_continue_sum, align 4
  %q150 = load i32, i32* %q, align 4
  %32 = add i32 %multi_continue_sum1, %q150
  store i32 %32, i32* %multi_continue_sum, align 4
  br label %while.cond39

while.cond51:                                     ; preds = %if.merge56, %while.merge41
  br i32 1, label %while.body52, label %while.merge53

while.body52:                                     ; preds = %while.cond51
  %counter1 = load i32, i32* %counter, align 4
  %33 = add i32 %counter1, 1
  store i32 %33, i32* %counter, align 4
  %infinite_loop_result1 = load i32, i32* %infinite_loop_result, align 4
  %counter154 = load i32, i32* %counter, align 4
  %34 = add i32 %infinite_loop_result1, %counter154
  store i32 %34, i32* %infinite_loop_result, align 4
  %counter157 = load i32, i32* %counter, align 4
  %35 = icmp sge i32 %counter157, 7
  br i1 %35, label %if.then55, label %if.merge56

while.merge53:                                    ; preds = %if.then55, %while.cond51
  %final_result = alloca i32, align 4
  %basic_sum158 = load i32, i32* %basic_sum, align 4
  %break_sum159 = load i32, i32* %break_sum, align 4
  %36 = add i32 %basic_sum158, %break_sum159
  %continue_sum160 = load i32, i32* %continue_sum, align 4
  %37 = add i32 %36, %continue_sum160
  %nested_sum161 = load i32, i32* %nested_sum, align 4
  %38 = add i32 %37, %nested_sum161
  %complex_sum162 = load i32, i32* %complex_sum, align 4
  %39 = add i32 %38, %complex_sum162
  %multi_continue_sum163 = load i32, i32* %multi_continue_sum, align 4
  %40 = add i32 %39, %multi_continue_sum163
  %infinite_loop_result164 = load i32, i32* %infinite_loop_result, align 4
  %41 = add i32 %40, %infinite_loop_result164
  store i32 %41, i32* %final_result, align 4
  %control_flow_check = alloca i32, align 4
  store i32 0, i32* %control_flow_check, align 4
  %break_count167 = load i32, i32* %break_count, align 4
  %42 = icmp eq i32 %break_count167, 2
  br i1 %42, label %if.then65, label %if.merge66

if.then55:                                        ; preds = %while.body52
  br label %while.merge53
  br label %if.merge56

if.merge56:                                       ; preds = %if.then55, %while.body52
  br label %while.cond51

if.then65:                                        ; preds = %while.merge53
  %control_flow_check1 = load i32, i32* %control_flow_check, align 4
  %43 = add i32 %control_flow_check1, 1
  store i32 %43, i32* %control_flow_check, align 4
  br label %if.merge66

if.merge66:                                       ; preds = %if.then65, %while.merge53
  %continue_count170 = load i32, i32* %continue_count, align 4
  %44 = icmp eq i32 %continue_count170, 5
  br i1 %44, label %if.then68, label %if.merge69

if.then68:                                        ; preds = %if.merge66
  %control_flow_check171 = load i32, i32* %control_flow_check, align 4
  %45 = add i32 %control_flow_check171, 1
  store i32 %45, i32* %control_flow_check, align 4
  br label %if.merge69

if.merge69:                                       ; preds = %if.then68, %if.merge66
  %skip_count174 = load i32, i32* %skip_count, align 4
  %46 = icmp eq i32 %skip_count174, 2
  br i1 %46, label %if.then72, label %if.merge73

if.then72:                                        ; preds = %if.merge69
  %control_flow_check175 = load i32, i32* %control_flow_check, align 4
  %47 = add i32 %control_flow_check175, 1
  store i32 %47, i32* %control_flow_check, align 4
  br label %if.merge73

if.merge73:                                       ; preds = %if.then72, %if.merge69
  %loop_count178 = load i32, i32* %loop_count, align 4
  %48 = icmp eq i32 %loop_count178, 7
  br i1 %48, label %if.then76, label %if.merge77

if.then76:                                        ; preds = %if.merge73
  %control_flow_check179 = load i32, i32* %control_flow_check, align 4
  %49 = add i32 %control_flow_check179, 1
  store i32 %49, i32* %control_flow_check, align 4
  br label %if.merge77

if.merge77:                                       ; preds = %if.then76, %if.merge73
  %final_result1 = load i32, i32* %final_result, align 4
  %control_flow_check180 = load i32, i32* %control_flow_check, align 4
  %50 = add i32 %final_result1, %control_flow_check180
  ret i32 %50
}
