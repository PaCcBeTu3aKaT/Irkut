; ModuleID = 'science.c'
source_filename = "science.c"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

$irkut_scale.resolver = comdat any

$irkut_add_scaled.resolver = comdat any

$irkut_matmul.resolver = comdat any

$irkut_laplacian.resolver = comdat any

@__cpu_model = external dso_local local_unnamed_addr global { i32, i32, i32, [1 x i32] }

@irkut_scale.ifunc = weak_odr dso_local alias void (i32, double, ptr, ptr), ptr @irkut_scale
@irkut_add_scaled.ifunc = weak_odr dso_local alias void (i32, double, ptr, ptr, ptr), ptr @irkut_add_scaled
@irkut_matmul.ifunc = weak_odr dso_local alias void (i32, i32, i32, ptr, ptr, ptr), ptr @irkut_matmul
@irkut_laplacian.ifunc = weak_odr dso_local alias void (i32, i32, ptr, ptr, ptr, ptr), ptr @irkut_laplacian

@irkut_scale = weak_odr dso_local ifunc void (i32, double, ptr, ptr), ptr @irkut_scale.resolver
@irkut_add_scaled = weak_odr dso_local ifunc void (i32, double, ptr, ptr, ptr), ptr @irkut_add_scaled.resolver
@irkut_matmul = weak_odr dso_local ifunc void (i32, i32, i32, ptr, ptr, ptr), ptr @irkut_matmul.resolver
@irkut_laplacian = weak_odr dso_local ifunc void (i32, i32, ptr, ptr, ptr, ptr), ptr @irkut_laplacian.resolver

; Function Attrs: mustprogress nofree norecurse nosync nounwind willreturn memory(none) uwtable
define dso_local noundef i32 @irkut_science_abi() local_unnamed_addr #0 {
  ret i32 1
}

; Function Attrs: nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable
define dso_local void @irkut_scale.avx512f.0(i32 noundef %0, double noundef %1, ptr nocapture noundef readonly %2, ptr nocapture noundef writeonly %3) #1 {
  %5 = icmp sgt i32 %0, 0
  br i1 %5, label %6, label %78

6:                                                ; preds = %4
  %7 = ptrtoint ptr %3 to i64
  %8 = ptrtoint ptr %2 to i64
  %9 = zext nneg i32 %0 to i64
  %10 = icmp ult i32 %0, 4
  %11 = sub i64 %7, %8
  %12 = icmp ult i64 %11, 256
  %13 = or i1 %10, %12
  br i1 %13, label %45, label %14

14:                                               ; preds = %6
  %15 = icmp ult i32 %0, 32
  br i1 %15, label %63, label %16

16:                                               ; preds = %14
  %17 = and i64 %9, 2147483616
  %18 = insertelement <8 x double> poison, double %1, i64 0
  %19 = shufflevector <8 x double> %18, <8 x double> poison, <8 x i32> zeroinitializer
  br label %20

20:                                               ; preds = %20, %16
  %21 = phi i64 [ 0, %16 ], [ %38, %20 ]
  %22 = getelementptr inbounds double, ptr %2, i64 %21
  %23 = getelementptr inbounds i8, ptr %22, i64 64
  %24 = getelementptr inbounds i8, ptr %22, i64 128
  %25 = getelementptr inbounds i8, ptr %22, i64 192
  %26 = load <8 x double>, ptr %22, align 8, !tbaa !5
  %27 = load <8 x double>, ptr %23, align 8, !tbaa !5
  %28 = load <8 x double>, ptr %24, align 8, !tbaa !5
  %29 = load <8 x double>, ptr %25, align 8, !tbaa !5
  %30 = fmul <8 x double> %26, %19
  %31 = fmul <8 x double> %27, %19
  %32 = fmul <8 x double> %28, %19
  %33 = fmul <8 x double> %29, %19
  %34 = getelementptr inbounds double, ptr %3, i64 %21
  %35 = getelementptr inbounds i8, ptr %34, i64 64
  %36 = getelementptr inbounds i8, ptr %34, i64 128
  %37 = getelementptr inbounds i8, ptr %34, i64 192
  store <8 x double> %30, ptr %34, align 8, !tbaa !5
  store <8 x double> %31, ptr %35, align 8, !tbaa !5
  store <8 x double> %32, ptr %36, align 8, !tbaa !5
  store <8 x double> %33, ptr %37, align 8, !tbaa !5
  %38 = add nuw i64 %21, 32
  %39 = icmp eq i64 %38, %17
  br i1 %39, label %40, label %20, !llvm.loop !9

40:                                               ; preds = %20
  %41 = icmp eq i64 %17, %9
  br i1 %41, label %78, label %42

42:                                               ; preds = %40
  %43 = and i64 %9, 28
  %44 = icmp eq i64 %43, 0
  br i1 %44, label %45, label %63

45:                                               ; preds = %76, %6, %42
  %46 = phi i64 [ 0, %6 ], [ %17, %42 ], [ %65, %76 ]
  %47 = and i64 %9, 3
  %48 = icmp eq i64 %47, 0
  br i1 %48, label %59, label %49

49:                                               ; preds = %45, %49
  %50 = phi i64 [ %56, %49 ], [ %46, %45 ]
  %51 = phi i64 [ %57, %49 ], [ 0, %45 ]
  %52 = getelementptr inbounds double, ptr %2, i64 %50
  %53 = load double, ptr %52, align 8, !tbaa !5
  %54 = fmul double %53, %1
  %55 = getelementptr inbounds double, ptr %3, i64 %50
  store double %54, ptr %55, align 8, !tbaa !5
  %56 = add nuw nsw i64 %50, 1
  %57 = add i64 %51, 1
  %58 = icmp eq i64 %57, %47
  br i1 %58, label %59, label %49, !llvm.loop !13

59:                                               ; preds = %49, %45
  %60 = phi i64 [ %46, %45 ], [ %56, %49 ]
  %61 = sub nsw i64 %46, %9
  %62 = icmp ugt i64 %61, -4
  br i1 %62, label %78, label %79

63:                                               ; preds = %14, %42
  %64 = phi i64 [ %17, %42 ], [ 0, %14 ]
  %65 = and i64 %9, 2147483644
  %66 = insertelement <4 x double> poison, double %1, i64 0
  %67 = shufflevector <4 x double> %66, <4 x double> poison, <4 x i32> zeroinitializer
  br label %68

68:                                               ; preds = %68, %63
  %69 = phi i64 [ %64, %63 ], [ %74, %68 ]
  %70 = getelementptr inbounds double, ptr %2, i64 %69
  %71 = load <4 x double>, ptr %70, align 8, !tbaa !5
  %72 = fmul <4 x double> %71, %67
  %73 = getelementptr inbounds double, ptr %3, i64 %69
  store <4 x double> %72, ptr %73, align 8, !tbaa !5
  %74 = add nuw i64 %69, 4
  %75 = icmp eq i64 %74, %65
  br i1 %75, label %76, label %68, !llvm.loop !15

76:                                               ; preds = %68
  %77 = icmp eq i64 %65, %9
  br i1 %77, label %78, label %45

78:                                               ; preds = %59, %79, %40, %76, %4
  ret void

79:                                               ; preds = %59, %79
  %80 = phi i64 [ %100, %79 ], [ %60, %59 ]
  %81 = getelementptr inbounds double, ptr %2, i64 %80
  %82 = load double, ptr %81, align 8, !tbaa !5
  %83 = fmul double %82, %1
  %84 = getelementptr inbounds double, ptr %3, i64 %80
  store double %83, ptr %84, align 8, !tbaa !5
  %85 = add nuw nsw i64 %80, 1
  %86 = getelementptr inbounds double, ptr %2, i64 %85
  %87 = load double, ptr %86, align 8, !tbaa !5
  %88 = fmul double %87, %1
  %89 = getelementptr inbounds double, ptr %3, i64 %85
  store double %88, ptr %89, align 8, !tbaa !5
  %90 = add nuw nsw i64 %80, 2
  %91 = getelementptr inbounds double, ptr %2, i64 %90
  %92 = load double, ptr %91, align 8, !tbaa !5
  %93 = fmul double %92, %1
  %94 = getelementptr inbounds double, ptr %3, i64 %90
  store double %93, ptr %94, align 8, !tbaa !5
  %95 = add nuw nsw i64 %80, 3
  %96 = getelementptr inbounds double, ptr %2, i64 %95
  %97 = load double, ptr %96, align 8, !tbaa !5
  %98 = fmul double %97, %1
  %99 = getelementptr inbounds double, ptr %3, i64 %95
  store double %98, ptr %99, align 8, !tbaa !5
  %100 = add nuw nsw i64 %80, 4
  %101 = icmp eq i64 %100, %9
  br i1 %101, label %78, label %79, !llvm.loop !16
}

; Function Attrs: nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable
define dso_local void @irkut_scale.avx2.1(i32 noundef %0, double noundef %1, ptr nocapture noundef readonly %2, ptr nocapture noundef writeonly %3) #2 {
  %5 = icmp sgt i32 %0, 0
  br i1 %5, label %6, label %78

6:                                                ; preds = %4
  %7 = ptrtoint ptr %3 to i64
  %8 = ptrtoint ptr %2 to i64
  %9 = zext nneg i32 %0 to i64
  %10 = icmp ult i32 %0, 4
  %11 = sub i64 %7, %8
  %12 = icmp ult i64 %11, 128
  %13 = or i1 %10, %12
  br i1 %13, label %45, label %14

14:                                               ; preds = %6
  %15 = icmp ult i32 %0, 16
  br i1 %15, label %63, label %16

16:                                               ; preds = %14
  %17 = and i64 %9, 2147483632
  %18 = insertelement <4 x double> poison, double %1, i64 0
  %19 = shufflevector <4 x double> %18, <4 x double> poison, <4 x i32> zeroinitializer
  br label %20

20:                                               ; preds = %20, %16
  %21 = phi i64 [ 0, %16 ], [ %38, %20 ]
  %22 = getelementptr inbounds double, ptr %2, i64 %21
  %23 = getelementptr inbounds i8, ptr %22, i64 32
  %24 = getelementptr inbounds i8, ptr %22, i64 64
  %25 = getelementptr inbounds i8, ptr %22, i64 96
  %26 = load <4 x double>, ptr %22, align 8, !tbaa !5
  %27 = load <4 x double>, ptr %23, align 8, !tbaa !5
  %28 = load <4 x double>, ptr %24, align 8, !tbaa !5
  %29 = load <4 x double>, ptr %25, align 8, !tbaa !5
  %30 = fmul <4 x double> %26, %19
  %31 = fmul <4 x double> %27, %19
  %32 = fmul <4 x double> %28, %19
  %33 = fmul <4 x double> %29, %19
  %34 = getelementptr inbounds double, ptr %3, i64 %21
  %35 = getelementptr inbounds i8, ptr %34, i64 32
  %36 = getelementptr inbounds i8, ptr %34, i64 64
  %37 = getelementptr inbounds i8, ptr %34, i64 96
  store <4 x double> %30, ptr %34, align 8, !tbaa !5
  store <4 x double> %31, ptr %35, align 8, !tbaa !5
  store <4 x double> %32, ptr %36, align 8, !tbaa !5
  store <4 x double> %33, ptr %37, align 8, !tbaa !5
  %38 = add nuw i64 %21, 16
  %39 = icmp eq i64 %38, %17
  br i1 %39, label %40, label %20, !llvm.loop !17

40:                                               ; preds = %20
  %41 = icmp eq i64 %17, %9
  br i1 %41, label %78, label %42

42:                                               ; preds = %40
  %43 = and i64 %9, 12
  %44 = icmp eq i64 %43, 0
  br i1 %44, label %45, label %63

45:                                               ; preds = %76, %6, %42
  %46 = phi i64 [ 0, %6 ], [ %17, %42 ], [ %65, %76 ]
  %47 = and i64 %9, 3
  %48 = icmp eq i64 %47, 0
  br i1 %48, label %59, label %49

49:                                               ; preds = %45, %49
  %50 = phi i64 [ %56, %49 ], [ %46, %45 ]
  %51 = phi i64 [ %57, %49 ], [ 0, %45 ]
  %52 = getelementptr inbounds double, ptr %2, i64 %50
  %53 = load double, ptr %52, align 8, !tbaa !5
  %54 = fmul double %53, %1
  %55 = getelementptr inbounds double, ptr %3, i64 %50
  store double %54, ptr %55, align 8, !tbaa !5
  %56 = add nuw nsw i64 %50, 1
  %57 = add i64 %51, 1
  %58 = icmp eq i64 %57, %47
  br i1 %58, label %59, label %49, !llvm.loop !18

59:                                               ; preds = %49, %45
  %60 = phi i64 [ %46, %45 ], [ %56, %49 ]
  %61 = sub nsw i64 %46, %9
  %62 = icmp ugt i64 %61, -4
  br i1 %62, label %78, label %79

63:                                               ; preds = %14, %42
  %64 = phi i64 [ %17, %42 ], [ 0, %14 ]
  %65 = and i64 %9, 2147483644
  %66 = insertelement <4 x double> poison, double %1, i64 0
  %67 = shufflevector <4 x double> %66, <4 x double> poison, <4 x i32> zeroinitializer
  br label %68

68:                                               ; preds = %68, %63
  %69 = phi i64 [ %64, %63 ], [ %74, %68 ]
  %70 = getelementptr inbounds double, ptr %2, i64 %69
  %71 = load <4 x double>, ptr %70, align 8, !tbaa !5
  %72 = fmul <4 x double> %71, %67
  %73 = getelementptr inbounds double, ptr %3, i64 %69
  store <4 x double> %72, ptr %73, align 8, !tbaa !5
  %74 = add nuw i64 %69, 4
  %75 = icmp eq i64 %74, %65
  br i1 %75, label %76, label %68, !llvm.loop !19

76:                                               ; preds = %68
  %77 = icmp eq i64 %65, %9
  br i1 %77, label %78, label %45

78:                                               ; preds = %59, %79, %40, %76, %4
  ret void

79:                                               ; preds = %59, %79
  %80 = phi i64 [ %100, %79 ], [ %60, %59 ]
  %81 = getelementptr inbounds double, ptr %2, i64 %80
  %82 = load double, ptr %81, align 8, !tbaa !5
  %83 = fmul double %82, %1
  %84 = getelementptr inbounds double, ptr %3, i64 %80
  store double %83, ptr %84, align 8, !tbaa !5
  %85 = add nuw nsw i64 %80, 1
  %86 = getelementptr inbounds double, ptr %2, i64 %85
  %87 = load double, ptr %86, align 8, !tbaa !5
  %88 = fmul double %87, %1
  %89 = getelementptr inbounds double, ptr %3, i64 %85
  store double %88, ptr %89, align 8, !tbaa !5
  %90 = add nuw nsw i64 %80, 2
  %91 = getelementptr inbounds double, ptr %2, i64 %90
  %92 = load double, ptr %91, align 8, !tbaa !5
  %93 = fmul double %92, %1
  %94 = getelementptr inbounds double, ptr %3, i64 %90
  store double %93, ptr %94, align 8, !tbaa !5
  %95 = add nuw nsw i64 %80, 3
  %96 = getelementptr inbounds double, ptr %2, i64 %95
  %97 = load double, ptr %96, align 8, !tbaa !5
  %98 = fmul double %97, %1
  %99 = getelementptr inbounds double, ptr %3, i64 %95
  store double %98, ptr %99, align 8, !tbaa !5
  %100 = add nuw nsw i64 %80, 4
  %101 = icmp eq i64 %100, %9
  br i1 %101, label %78, label %79, !llvm.loop !20
}

; Function Attrs: nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable
define dso_local void @irkut_scale.default.2(i32 noundef %0, double noundef %1, ptr nocapture noundef readonly %2, ptr nocapture noundef writeonly %3) #3 {
  %5 = icmp sgt i32 %0, 0
  br i1 %5, label %6, label %50

6:                                                ; preds = %4
  %7 = ptrtoint ptr %3 to i64
  %8 = ptrtoint ptr %2 to i64
  %9 = zext nneg i32 %0 to i64
  %10 = icmp ult i32 %0, 4
  %11 = sub i64 %7, %8
  %12 = icmp ult i64 %11, 32
  %13 = or i1 %10, %12
  br i1 %13, label %14, label %32

14:                                               ; preds = %48, %6
  %15 = phi i64 [ 0, %6 ], [ %33, %48 ]
  %16 = and i64 %9, 3
  %17 = icmp eq i64 %16, 0
  br i1 %17, label %28, label %18

18:                                               ; preds = %14, %18
  %19 = phi i64 [ %25, %18 ], [ %15, %14 ]
  %20 = phi i64 [ %26, %18 ], [ 0, %14 ]
  %21 = getelementptr inbounds double, ptr %2, i64 %19
  %22 = load double, ptr %21, align 8, !tbaa !5
  %23 = fmul double %22, %1
  %24 = getelementptr inbounds double, ptr %3, i64 %19
  store double %23, ptr %24, align 8, !tbaa !5
  %25 = add nuw nsw i64 %19, 1
  %26 = add i64 %20, 1
  %27 = icmp eq i64 %26, %16
  br i1 %27, label %28, label %18, !llvm.loop !21

28:                                               ; preds = %18, %14
  %29 = phi i64 [ %15, %14 ], [ %25, %18 ]
  %30 = sub nsw i64 %15, %9
  %31 = icmp ugt i64 %30, -4
  br i1 %31, label %50, label %51

32:                                               ; preds = %6
  %33 = and i64 %9, 2147483644
  %34 = insertelement <2 x double> poison, double %1, i64 0
  %35 = shufflevector <2 x double> %34, <2 x double> poison, <2 x i32> zeroinitializer
  br label %36

36:                                               ; preds = %36, %32
  %37 = phi i64 [ 0, %32 ], [ %46, %36 ]
  %38 = getelementptr inbounds double, ptr %2, i64 %37
  %39 = getelementptr inbounds i8, ptr %38, i64 16
  %40 = load <2 x double>, ptr %38, align 8, !tbaa !5
  %41 = load <2 x double>, ptr %39, align 8, !tbaa !5
  %42 = fmul <2 x double> %40, %35
  %43 = fmul <2 x double> %41, %35
  %44 = getelementptr inbounds double, ptr %3, i64 %37
  %45 = getelementptr inbounds i8, ptr %44, i64 16
  store <2 x double> %42, ptr %44, align 8, !tbaa !5
  store <2 x double> %43, ptr %45, align 8, !tbaa !5
  %46 = add nuw i64 %37, 4
  %47 = icmp eq i64 %46, %33
  br i1 %47, label %48, label %36, !llvm.loop !22

48:                                               ; preds = %36
  %49 = icmp eq i64 %33, %9
  br i1 %49, label %50, label %14

50:                                               ; preds = %28, %51, %48, %4
  ret void

51:                                               ; preds = %28, %51
  %52 = phi i64 [ %72, %51 ], [ %29, %28 ]
  %53 = getelementptr inbounds double, ptr %2, i64 %52
  %54 = load double, ptr %53, align 8, !tbaa !5
  %55 = fmul double %54, %1
  %56 = getelementptr inbounds double, ptr %3, i64 %52
  store double %55, ptr %56, align 8, !tbaa !5
  %57 = add nuw nsw i64 %52, 1
  %58 = getelementptr inbounds double, ptr %2, i64 %57
  %59 = load double, ptr %58, align 8, !tbaa !5
  %60 = fmul double %59, %1
  %61 = getelementptr inbounds double, ptr %3, i64 %57
  store double %60, ptr %61, align 8, !tbaa !5
  %62 = add nuw nsw i64 %52, 2
  %63 = getelementptr inbounds double, ptr %2, i64 %62
  %64 = load double, ptr %63, align 8, !tbaa !5
  %65 = fmul double %64, %1
  %66 = getelementptr inbounds double, ptr %3, i64 %62
  store double %65, ptr %66, align 8, !tbaa !5
  %67 = add nuw nsw i64 %52, 3
  %68 = getelementptr inbounds double, ptr %2, i64 %67
  %69 = load double, ptr %68, align 8, !tbaa !5
  %70 = fmul double %69, %1
  %71 = getelementptr inbounds double, ptr %3, i64 %67
  store double %70, ptr %71, align 8, !tbaa !5
  %72 = add nuw nsw i64 %52, 4
  %73 = icmp eq i64 %72, %9
  br i1 %73, label %50, label %51, !llvm.loop !23
}

define weak_odr ptr @irkut_scale.resolver() comdat {
  tail call void @__cpu_indicator_init()
  %1 = load i32, ptr getelementptr inbounds (i8, ptr @__cpu_model, i64 12), align 4
  %2 = and i32 %1, 32768
  %3 = icmp eq i32 %2, 0
  %4 = and i32 %1, 1024
  %5 = icmp eq i32 %4, 0
  %6 = select i1 %5, ptr @irkut_scale.default.2, ptr @irkut_scale.avx2.1
  %7 = select i1 %3, ptr %6, ptr @irkut_scale.avx512f.0
  ret ptr %7
}

; Function Attrs: nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable
define dso_local void @irkut_add_scaled.avx512f.0(i32 noundef %0, double noundef %1, ptr nocapture noundef readonly %2, ptr nocapture noundef readonly %3, ptr nocapture noundef writeonly %4) #1 {
  %6 = ptrtoint ptr %3 to i64
  %7 = ptrtoint ptr %2 to i64
  %8 = ptrtoint ptr %4 to i64
  %9 = icmp sgt i32 %0, 0
  br i1 %9, label %10, label %97

10:                                               ; preds = %5
  %11 = zext nneg i32 %0 to i64
  %12 = icmp ult i32 %0, 4
  br i1 %12, label %62, label %13

13:                                               ; preds = %10
  %14 = sub i64 %8, %7
  %15 = icmp ult i64 %14, 256
  %16 = sub i64 %8, %6
  %17 = icmp ult i64 %16, 256
  %18 = or i1 %15, %17
  br i1 %18, label %62, label %19

19:                                               ; preds = %13
  %20 = icmp ult i32 %0, 32
  br i1 %20, label %79, label %21

21:                                               ; preds = %19
  %22 = and i64 %11, 2147483616
  %23 = insertelement <8 x double> poison, double %1, i64 0
  %24 = shufflevector <8 x double> %23, <8 x double> poison, <8 x i32> zeroinitializer
  br label %25

25:                                               ; preds = %25, %21
  %26 = phi i64 [ 0, %21 ], [ %55, %25 ]
  %27 = getelementptr inbounds double, ptr %2, i64 %26
  %28 = getelementptr inbounds i8, ptr %27, i64 64
  %29 = getelementptr inbounds i8, ptr %27, i64 128
  %30 = getelementptr inbounds i8, ptr %27, i64 192
  %31 = load <8 x double>, ptr %27, align 8, !tbaa !5
  %32 = load <8 x double>, ptr %28, align 8, !tbaa !5
  %33 = load <8 x double>, ptr %29, align 8, !tbaa !5
  %34 = load <8 x double>, ptr %30, align 8, !tbaa !5
  %35 = getelementptr inbounds double, ptr %3, i64 %26
  %36 = getelementptr inbounds i8, ptr %35, i64 64
  %37 = getelementptr inbounds i8, ptr %35, i64 128
  %38 = getelementptr inbounds i8, ptr %35, i64 192
  %39 = load <8 x double>, ptr %35, align 8, !tbaa !5
  %40 = load <8 x double>, ptr %36, align 8, !tbaa !5
  %41 = load <8 x double>, ptr %37, align 8, !tbaa !5
  %42 = load <8 x double>, ptr %38, align 8, !tbaa !5
  %43 = fmul <8 x double> %39, %24
  %44 = fmul <8 x double> %40, %24
  %45 = fmul <8 x double> %41, %24
  %46 = fmul <8 x double> %42, %24
  %47 = fadd <8 x double> %31, %43
  %48 = fadd <8 x double> %32, %44
  %49 = fadd <8 x double> %33, %45
  %50 = fadd <8 x double> %34, %46
  %51 = getelementptr inbounds double, ptr %4, i64 %26
  %52 = getelementptr inbounds i8, ptr %51, i64 64
  %53 = getelementptr inbounds i8, ptr %51, i64 128
  %54 = getelementptr inbounds i8, ptr %51, i64 192
  store <8 x double> %47, ptr %51, align 8, !tbaa !5
  store <8 x double> %48, ptr %52, align 8, !tbaa !5
  store <8 x double> %49, ptr %53, align 8, !tbaa !5
  store <8 x double> %50, ptr %54, align 8, !tbaa !5
  %55 = add nuw i64 %26, 32
  %56 = icmp eq i64 %55, %22
  br i1 %56, label %57, label %25, !llvm.loop !24

57:                                               ; preds = %25
  %58 = icmp eq i64 %22, %11
  br i1 %58, label %97, label %59

59:                                               ; preds = %57
  %60 = and i64 %11, 28
  %61 = icmp eq i64 %60, 0
  br i1 %61, label %62, label %79

62:                                               ; preds = %95, %13, %10, %59
  %63 = phi i64 [ 0, %10 ], [ 0, %13 ], [ %22, %59 ], [ %81, %95 ]
  %64 = and i64 %11, 1
  %65 = icmp eq i64 %64, 0
  br i1 %65, label %75, label %66

66:                                               ; preds = %62
  %67 = getelementptr inbounds double, ptr %2, i64 %63
  %68 = load double, ptr %67, align 8, !tbaa !5
  %69 = getelementptr inbounds double, ptr %3, i64 %63
  %70 = load double, ptr %69, align 8, !tbaa !5
  %71 = fmul double %70, %1
  %72 = fadd double %68, %71
  %73 = getelementptr inbounds double, ptr %4, i64 %63
  store double %72, ptr %73, align 8, !tbaa !5
  %74 = or disjoint i64 %63, 1
  br label %75

75:                                               ; preds = %66, %62
  %76 = phi i64 [ %63, %62 ], [ %74, %66 ]
  %77 = add nsw i64 %11, -1
  %78 = icmp eq i64 %63, %77
  br i1 %78, label %97, label %98

79:                                               ; preds = %19, %59
  %80 = phi i64 [ %22, %59 ], [ 0, %19 ]
  %81 = and i64 %11, 2147483644
  %82 = insertelement <4 x double> poison, double %1, i64 0
  %83 = shufflevector <4 x double> %82, <4 x double> poison, <4 x i32> zeroinitializer
  br label %84

84:                                               ; preds = %84, %79
  %85 = phi i64 [ %80, %79 ], [ %93, %84 ]
  %86 = getelementptr inbounds double, ptr %2, i64 %85
  %87 = load <4 x double>, ptr %86, align 8, !tbaa !5
  %88 = getelementptr inbounds double, ptr %3, i64 %85
  %89 = load <4 x double>, ptr %88, align 8, !tbaa !5
  %90 = fmul <4 x double> %89, %83
  %91 = fadd <4 x double> %87, %90
  %92 = getelementptr inbounds double, ptr %4, i64 %85
  store <4 x double> %91, ptr %92, align 8, !tbaa !5
  %93 = add nuw i64 %85, 4
  %94 = icmp eq i64 %93, %81
  br i1 %94, label %95, label %84, !llvm.loop !25

95:                                               ; preds = %84
  %96 = icmp eq i64 %81, %11
  br i1 %96, label %97, label %62

97:                                               ; preds = %75, %98, %57, %95, %5
  ret void

98:                                               ; preds = %75, %98
  %99 = phi i64 [ %115, %98 ], [ %76, %75 ]
  %100 = getelementptr inbounds double, ptr %2, i64 %99
  %101 = load double, ptr %100, align 8, !tbaa !5
  %102 = getelementptr inbounds double, ptr %3, i64 %99
  %103 = load double, ptr %102, align 8, !tbaa !5
  %104 = fmul double %103, %1
  %105 = fadd double %101, %104
  %106 = getelementptr inbounds double, ptr %4, i64 %99
  store double %105, ptr %106, align 8, !tbaa !5
  %107 = add nuw nsw i64 %99, 1
  %108 = getelementptr inbounds double, ptr %2, i64 %107
  %109 = load double, ptr %108, align 8, !tbaa !5
  %110 = getelementptr inbounds double, ptr %3, i64 %107
  %111 = load double, ptr %110, align 8, !tbaa !5
  %112 = fmul double %111, %1
  %113 = fadd double %109, %112
  %114 = getelementptr inbounds double, ptr %4, i64 %107
  store double %113, ptr %114, align 8, !tbaa !5
  %115 = add nuw nsw i64 %99, 2
  %116 = icmp eq i64 %115, %11
  br i1 %116, label %97, label %98, !llvm.loop !26
}

; Function Attrs: nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable
define dso_local void @irkut_add_scaled.avx2.1(i32 noundef %0, double noundef %1, ptr nocapture noundef readonly %2, ptr nocapture noundef readonly %3, ptr nocapture noundef writeonly %4) #2 {
  %6 = ptrtoint ptr %3 to i64
  %7 = ptrtoint ptr %2 to i64
  %8 = ptrtoint ptr %4 to i64
  %9 = icmp sgt i32 %0, 0
  br i1 %9, label %10, label %97

10:                                               ; preds = %5
  %11 = zext nneg i32 %0 to i64
  %12 = icmp ult i32 %0, 4
  br i1 %12, label %62, label %13

13:                                               ; preds = %10
  %14 = sub i64 %8, %7
  %15 = icmp ult i64 %14, 128
  %16 = sub i64 %8, %6
  %17 = icmp ult i64 %16, 128
  %18 = or i1 %15, %17
  br i1 %18, label %62, label %19

19:                                               ; preds = %13
  %20 = icmp ult i32 %0, 16
  br i1 %20, label %79, label %21

21:                                               ; preds = %19
  %22 = and i64 %11, 2147483632
  %23 = insertelement <4 x double> poison, double %1, i64 0
  %24 = shufflevector <4 x double> %23, <4 x double> poison, <4 x i32> zeroinitializer
  br label %25

25:                                               ; preds = %25, %21
  %26 = phi i64 [ 0, %21 ], [ %55, %25 ]
  %27 = getelementptr inbounds double, ptr %2, i64 %26
  %28 = getelementptr inbounds i8, ptr %27, i64 32
  %29 = getelementptr inbounds i8, ptr %27, i64 64
  %30 = getelementptr inbounds i8, ptr %27, i64 96
  %31 = load <4 x double>, ptr %27, align 8, !tbaa !5
  %32 = load <4 x double>, ptr %28, align 8, !tbaa !5
  %33 = load <4 x double>, ptr %29, align 8, !tbaa !5
  %34 = load <4 x double>, ptr %30, align 8, !tbaa !5
  %35 = getelementptr inbounds double, ptr %3, i64 %26
  %36 = getelementptr inbounds i8, ptr %35, i64 32
  %37 = getelementptr inbounds i8, ptr %35, i64 64
  %38 = getelementptr inbounds i8, ptr %35, i64 96
  %39 = load <4 x double>, ptr %35, align 8, !tbaa !5
  %40 = load <4 x double>, ptr %36, align 8, !tbaa !5
  %41 = load <4 x double>, ptr %37, align 8, !tbaa !5
  %42 = load <4 x double>, ptr %38, align 8, !tbaa !5
  %43 = fmul <4 x double> %39, %24
  %44 = fmul <4 x double> %40, %24
  %45 = fmul <4 x double> %41, %24
  %46 = fmul <4 x double> %42, %24
  %47 = fadd <4 x double> %31, %43
  %48 = fadd <4 x double> %32, %44
  %49 = fadd <4 x double> %33, %45
  %50 = fadd <4 x double> %34, %46
  %51 = getelementptr inbounds double, ptr %4, i64 %26
  %52 = getelementptr inbounds i8, ptr %51, i64 32
  %53 = getelementptr inbounds i8, ptr %51, i64 64
  %54 = getelementptr inbounds i8, ptr %51, i64 96
  store <4 x double> %47, ptr %51, align 8, !tbaa !5
  store <4 x double> %48, ptr %52, align 8, !tbaa !5
  store <4 x double> %49, ptr %53, align 8, !tbaa !5
  store <4 x double> %50, ptr %54, align 8, !tbaa !5
  %55 = add nuw i64 %26, 16
  %56 = icmp eq i64 %55, %22
  br i1 %56, label %57, label %25, !llvm.loop !27

57:                                               ; preds = %25
  %58 = icmp eq i64 %22, %11
  br i1 %58, label %97, label %59

59:                                               ; preds = %57
  %60 = and i64 %11, 12
  %61 = icmp eq i64 %60, 0
  br i1 %61, label %62, label %79

62:                                               ; preds = %95, %13, %10, %59
  %63 = phi i64 [ 0, %10 ], [ 0, %13 ], [ %22, %59 ], [ %81, %95 ]
  %64 = and i64 %11, 1
  %65 = icmp eq i64 %64, 0
  br i1 %65, label %75, label %66

66:                                               ; preds = %62
  %67 = getelementptr inbounds double, ptr %2, i64 %63
  %68 = load double, ptr %67, align 8, !tbaa !5
  %69 = getelementptr inbounds double, ptr %3, i64 %63
  %70 = load double, ptr %69, align 8, !tbaa !5
  %71 = fmul double %70, %1
  %72 = fadd double %68, %71
  %73 = getelementptr inbounds double, ptr %4, i64 %63
  store double %72, ptr %73, align 8, !tbaa !5
  %74 = or disjoint i64 %63, 1
  br label %75

75:                                               ; preds = %66, %62
  %76 = phi i64 [ %63, %62 ], [ %74, %66 ]
  %77 = add nsw i64 %11, -1
  %78 = icmp eq i64 %63, %77
  br i1 %78, label %97, label %98

79:                                               ; preds = %19, %59
  %80 = phi i64 [ %22, %59 ], [ 0, %19 ]
  %81 = and i64 %11, 2147483644
  %82 = insertelement <4 x double> poison, double %1, i64 0
  %83 = shufflevector <4 x double> %82, <4 x double> poison, <4 x i32> zeroinitializer
  br label %84

84:                                               ; preds = %84, %79
  %85 = phi i64 [ %80, %79 ], [ %93, %84 ]
  %86 = getelementptr inbounds double, ptr %2, i64 %85
  %87 = load <4 x double>, ptr %86, align 8, !tbaa !5
  %88 = getelementptr inbounds double, ptr %3, i64 %85
  %89 = load <4 x double>, ptr %88, align 8, !tbaa !5
  %90 = fmul <4 x double> %89, %83
  %91 = fadd <4 x double> %87, %90
  %92 = getelementptr inbounds double, ptr %4, i64 %85
  store <4 x double> %91, ptr %92, align 8, !tbaa !5
  %93 = add nuw i64 %85, 4
  %94 = icmp eq i64 %93, %81
  br i1 %94, label %95, label %84, !llvm.loop !28

95:                                               ; preds = %84
  %96 = icmp eq i64 %81, %11
  br i1 %96, label %97, label %62

97:                                               ; preds = %75, %98, %57, %95, %5
  ret void

98:                                               ; preds = %75, %98
  %99 = phi i64 [ %115, %98 ], [ %76, %75 ]
  %100 = getelementptr inbounds double, ptr %2, i64 %99
  %101 = load double, ptr %100, align 8, !tbaa !5
  %102 = getelementptr inbounds double, ptr %3, i64 %99
  %103 = load double, ptr %102, align 8, !tbaa !5
  %104 = fmul double %103, %1
  %105 = fadd double %101, %104
  %106 = getelementptr inbounds double, ptr %4, i64 %99
  store double %105, ptr %106, align 8, !tbaa !5
  %107 = add nuw nsw i64 %99, 1
  %108 = getelementptr inbounds double, ptr %2, i64 %107
  %109 = load double, ptr %108, align 8, !tbaa !5
  %110 = getelementptr inbounds double, ptr %3, i64 %107
  %111 = load double, ptr %110, align 8, !tbaa !5
  %112 = fmul double %111, %1
  %113 = fadd double %109, %112
  %114 = getelementptr inbounds double, ptr %4, i64 %107
  store double %113, ptr %114, align 8, !tbaa !5
  %115 = add nuw nsw i64 %99, 2
  %116 = icmp eq i64 %115, %11
  br i1 %116, label %97, label %98, !llvm.loop !29
}

; Function Attrs: nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable
define dso_local void @irkut_add_scaled.default.2(i32 noundef %0, double noundef %1, ptr nocapture noundef readonly %2, ptr nocapture noundef readonly %3, ptr nocapture noundef writeonly %4) #3 {
  %6 = ptrtoint ptr %3 to i64
  %7 = ptrtoint ptr %2 to i64
  %8 = ptrtoint ptr %4 to i64
  %9 = icmp sgt i32 %0, 0
  br i1 %9, label %10, label %60

10:                                               ; preds = %5
  %11 = zext nneg i32 %0 to i64
  %12 = icmp ult i32 %0, 6
  br i1 %12, label %13, label %30

13:                                               ; preds = %58, %30, %10
  %14 = phi i64 [ 0, %30 ], [ 0, %10 ], [ %37, %58 ]
  %15 = and i64 %11, 1
  %16 = icmp eq i64 %15, 0
  br i1 %16, label %26, label %17

17:                                               ; preds = %13
  %18 = getelementptr inbounds double, ptr %2, i64 %14
  %19 = load double, ptr %18, align 8, !tbaa !5
  %20 = getelementptr inbounds double, ptr %3, i64 %14
  %21 = load double, ptr %20, align 8, !tbaa !5
  %22 = fmul double %21, %1
  %23 = fadd double %19, %22
  %24 = getelementptr inbounds double, ptr %4, i64 %14
  store double %23, ptr %24, align 8, !tbaa !5
  %25 = or disjoint i64 %14, 1
  br label %26

26:                                               ; preds = %17, %13
  %27 = phi i64 [ %14, %13 ], [ %25, %17 ]
  %28 = add nsw i64 %11, -1
  %29 = icmp eq i64 %14, %28
  br i1 %29, label %60, label %61

30:                                               ; preds = %10
  %31 = sub i64 %8, %7
  %32 = icmp ult i64 %31, 32
  %33 = sub i64 %8, %6
  %34 = icmp ult i64 %33, 32
  %35 = or i1 %32, %34
  br i1 %35, label %13, label %36

36:                                               ; preds = %30
  %37 = and i64 %11, 2147483644
  %38 = insertelement <2 x double> poison, double %1, i64 0
  %39 = shufflevector <2 x double> %38, <2 x double> poison, <2 x i32> zeroinitializer
  br label %40

40:                                               ; preds = %40, %36
  %41 = phi i64 [ 0, %36 ], [ %56, %40 ]
  %42 = getelementptr inbounds double, ptr %2, i64 %41
  %43 = getelementptr inbounds i8, ptr %42, i64 16
  %44 = load <2 x double>, ptr %42, align 8, !tbaa !5
  %45 = load <2 x double>, ptr %43, align 8, !tbaa !5
  %46 = getelementptr inbounds double, ptr %3, i64 %41
  %47 = getelementptr inbounds i8, ptr %46, i64 16
  %48 = load <2 x double>, ptr %46, align 8, !tbaa !5
  %49 = load <2 x double>, ptr %47, align 8, !tbaa !5
  %50 = fmul <2 x double> %48, %39
  %51 = fmul <2 x double> %49, %39
  %52 = fadd <2 x double> %44, %50
  %53 = fadd <2 x double> %45, %51
  %54 = getelementptr inbounds double, ptr %4, i64 %41
  %55 = getelementptr inbounds i8, ptr %54, i64 16
  store <2 x double> %52, ptr %54, align 8, !tbaa !5
  store <2 x double> %53, ptr %55, align 8, !tbaa !5
  %56 = add nuw i64 %41, 4
  %57 = icmp eq i64 %56, %37
  br i1 %57, label %58, label %40, !llvm.loop !30

58:                                               ; preds = %40
  %59 = icmp eq i64 %37, %11
  br i1 %59, label %60, label %13

60:                                               ; preds = %26, %61, %58, %5
  ret void

61:                                               ; preds = %26, %61
  %62 = phi i64 [ %78, %61 ], [ %27, %26 ]
  %63 = getelementptr inbounds double, ptr %2, i64 %62
  %64 = load double, ptr %63, align 8, !tbaa !5
  %65 = getelementptr inbounds double, ptr %3, i64 %62
  %66 = load double, ptr %65, align 8, !tbaa !5
  %67 = fmul double %66, %1
  %68 = fadd double %64, %67
  %69 = getelementptr inbounds double, ptr %4, i64 %62
  store double %68, ptr %69, align 8, !tbaa !5
  %70 = add nuw nsw i64 %62, 1
  %71 = getelementptr inbounds double, ptr %2, i64 %70
  %72 = load double, ptr %71, align 8, !tbaa !5
  %73 = getelementptr inbounds double, ptr %3, i64 %70
  %74 = load double, ptr %73, align 8, !tbaa !5
  %75 = fmul double %74, %1
  %76 = fadd double %72, %75
  %77 = getelementptr inbounds double, ptr %4, i64 %70
  store double %76, ptr %77, align 8, !tbaa !5
  %78 = add nuw nsw i64 %62, 2
  %79 = icmp eq i64 %78, %11
  br i1 %79, label %60, label %61, !llvm.loop !31
}

define weak_odr ptr @irkut_add_scaled.resolver() comdat {
  tail call void @__cpu_indicator_init()
  %1 = load i32, ptr getelementptr inbounds (i8, ptr @__cpu_model, i64 12), align 4
  %2 = and i32 %1, 32768
  %3 = icmp eq i32 %2, 0
  %4 = and i32 %1, 1024
  %5 = icmp eq i32 %4, 0
  %6 = select i1 %5, ptr @irkut_add_scaled.default.2, ptr @irkut_add_scaled.avx2.1
  %7 = select i1 %3, ptr %6, ptr @irkut_add_scaled.avx512f.0
  ret ptr %7
}

; Function Attrs: nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable
define dso_local void @irkut_matmul.avx512f.0(i32 noundef %0, i32 noundef %1, i32 noundef %2, ptr noalias nocapture noundef readonly %3, ptr noalias nocapture noundef readonly %4, ptr noalias nocapture noundef %5) #1 {
  %7 = sext i32 %0 to i64
  %8 = sext i32 %1 to i64
  %9 = sext i32 %2 to i64
  %10 = mul nsw i64 %9, %7
  %11 = icmp eq i64 %10, 0
  br i1 %11, label %14, label %12

12:                                               ; preds = %6
  %13 = shl i64 %10, 3
  tail call void @llvm.memset.p0.i64(ptr align 8 %5, i8 0, i64 %13, i1 false), !tbaa !5
  br label %14

14:                                               ; preds = %12, %6
  %15 = icmp eq i32 %0, 0
  %16 = icmp eq i32 %1, 0
  %17 = or i1 %15, %16
  %18 = icmp eq i32 %2, 0
  %19 = or i1 %17, %18
  br i1 %19, label %145, label %20

20:                                               ; preds = %14, %26
  %21 = phi i64 [ %28, %26 ], [ 64, %14 ]
  %22 = phi i64 [ %24, %26 ], [ 0, %14 ]
  %23 = tail call i64 @llvm.umin.i64(i64 %21, i64 %7)
  %24 = add nuw i64 %22, 64
  %25 = icmp ult i64 %22, %7
  br i1 %25, label %29, label %26

26:                                               ; preds = %35, %20
  %27 = icmp ult i64 %24, %7
  %28 = add i64 %21, 64
  br i1 %27, label %20, label %145, !llvm.loop !32

29:                                               ; preds = %20, %35
  %30 = phi i64 [ %37, %35 ], [ 64, %20 ]
  %31 = phi i64 [ %33, %35 ], [ 0, %20 ]
  %32 = tail call i64 @llvm.umin.i64(i64 %30, i64 %8)
  %33 = add nuw i64 %31, 64
  %34 = icmp ult i64 %31, %8
  br i1 %34, label %38, label %35

35:                                               ; preds = %60, %29
  %36 = icmp ult i64 %33, %8
  %37 = add i64 %30, 64
  br i1 %36, label %29, label %26, !llvm.loop !33

38:                                               ; preds = %29, %60
  %39 = phi i64 [ %63, %60 ], [ 0, %29 ]
  %40 = phi i64 [ %62, %60 ], [ 64, %29 ]
  %41 = phi i64 [ %46, %60 ], [ 0, %29 ]
  %42 = tail call i64 @llvm.umin.i64(i64 %40, i64 %9)
  %43 = shl i64 %39, 6
  %44 = sub i64 %42, %43
  %45 = tail call i64 @llvm.umin.i64(i64 %40, i64 %9)
  %46 = add nuw i64 %41, 64
  %47 = icmp ult i64 %41, %9
  br i1 %47, label %48, label %60

48:                                               ; preds = %38
  %49 = icmp ult i64 %44, 4
  %50 = icmp ult i64 %44, 32
  %51 = and i64 %42, 31
  %52 = sub i64 %44, %51
  %53 = icmp eq i64 %51, 0
  %54 = add i64 %41, %52
  %55 = icmp ult i64 %51, 4
  %56 = and i64 %42, 3
  %57 = sub i64 %44, %56
  %58 = add i64 %41, %57
  %59 = icmp eq i64 %56, 0
  br label %64

60:                                               ; preds = %142, %38
  %61 = icmp ult i64 %46, %9
  %62 = add i64 %40, 64
  %63 = add i64 %39, 1
  br i1 %61, label %38, label %35, !llvm.loop !34

64:                                               ; preds = %48, %142
  %65 = phi i64 [ %143, %142 ], [ %22, %48 ]
  %66 = mul i64 %65, %8
  %67 = getelementptr double, ptr %3, i64 %66
  %68 = mul i64 %65, %9
  %69 = getelementptr double, ptr %5, i64 %68
  br label %70

70:                                               ; preds = %139, %64
  %71 = phi i64 [ %31, %64 ], [ %140, %139 ]
  %72 = getelementptr double, ptr %67, i64 %71
  %73 = load double, ptr %72, align 8, !tbaa !5
  %74 = mul i64 %71, %9
  %75 = getelementptr double, ptr %4, i64 %74
  br i1 %49, label %127, label %76

76:                                               ; preds = %70
  br i1 %50, label %111, label %77

77:                                               ; preds = %76
  %78 = insertelement <8 x double> poison, double %73, i64 0
  %79 = shufflevector <8 x double> %78, <8 x double> poison, <8 x i32> zeroinitializer
  br label %80

80:                                               ; preds = %80, %77
  %81 = phi i64 [ 0, %77 ], [ %107, %80 ]
  %82 = add i64 %41, %81
  %83 = getelementptr double, ptr %75, i64 %82
  %84 = getelementptr i8, ptr %83, i64 64
  %85 = getelementptr i8, ptr %83, i64 128
  %86 = getelementptr i8, ptr %83, i64 192
  %87 = load <8 x double>, ptr %83, align 8, !tbaa !5
  %88 = load <8 x double>, ptr %84, align 8, !tbaa !5
  %89 = load <8 x double>, ptr %85, align 8, !tbaa !5
  %90 = load <8 x double>, ptr %86, align 8, !tbaa !5
  %91 = fmul <8 x double> %79, %87
  %92 = fmul <8 x double> %79, %88
  %93 = fmul <8 x double> %79, %89
  %94 = fmul <8 x double> %79, %90
  %95 = getelementptr double, ptr %69, i64 %82
  %96 = getelementptr i8, ptr %95, i64 64
  %97 = getelementptr i8, ptr %95, i64 128
  %98 = getelementptr i8, ptr %95, i64 192
  %99 = load <8 x double>, ptr %95, align 8, !tbaa !5
  %100 = load <8 x double>, ptr %96, align 8, !tbaa !5
  %101 = load <8 x double>, ptr %97, align 8, !tbaa !5
  %102 = load <8 x double>, ptr %98, align 8, !tbaa !5
  %103 = fadd <8 x double> %99, %91
  %104 = fadd <8 x double> %100, %92
  %105 = fadd <8 x double> %101, %93
  %106 = fadd <8 x double> %102, %94
  store <8 x double> %103, ptr %95, align 8, !tbaa !5
  store <8 x double> %104, ptr %96, align 8, !tbaa !5
  store <8 x double> %105, ptr %97, align 8, !tbaa !5
  store <8 x double> %106, ptr %98, align 8, !tbaa !5
  %107 = add nuw i64 %81, 32
  %108 = icmp eq i64 %107, %52
  br i1 %108, label %109, label %80, !llvm.loop !35

109:                                              ; preds = %80
  br i1 %53, label %139, label %110

110:                                              ; preds = %109
  br i1 %55, label %127, label %111

111:                                              ; preds = %76, %110
  %112 = phi i64 [ %52, %110 ], [ 0, %76 ]
  %113 = insertelement <4 x double> poison, double %73, i64 0
  %114 = shufflevector <4 x double> %113, <4 x double> poison, <4 x i32> zeroinitializer
  br label %115

115:                                              ; preds = %115, %111
  %116 = phi i64 [ %112, %111 ], [ %124, %115 ]
  %117 = add i64 %41, %116
  %118 = getelementptr double, ptr %75, i64 %117
  %119 = load <4 x double>, ptr %118, align 8, !tbaa !5
  %120 = fmul <4 x double> %114, %119
  %121 = getelementptr double, ptr %69, i64 %117
  %122 = load <4 x double>, ptr %121, align 8, !tbaa !5
  %123 = fadd <4 x double> %122, %120
  store <4 x double> %123, ptr %121, align 8, !tbaa !5
  %124 = add nuw i64 %116, 4
  %125 = icmp eq i64 %124, %57
  br i1 %125, label %126, label %115, !llvm.loop !36

126:                                              ; preds = %115
  br i1 %59, label %139, label %127

127:                                              ; preds = %126, %70, %110
  %128 = phi i64 [ %41, %70 ], [ %54, %110 ], [ %58, %126 ]
  br label %129

129:                                              ; preds = %127, %129
  %130 = phi i64 [ %137, %129 ], [ %128, %127 ]
  %131 = getelementptr double, ptr %75, i64 %130
  %132 = load double, ptr %131, align 8, !tbaa !5
  %133 = fmul double %73, %132
  %134 = getelementptr double, ptr %69, i64 %130
  %135 = load double, ptr %134, align 8, !tbaa !5
  %136 = fadd double %135, %133
  store double %136, ptr %134, align 8, !tbaa !5
  %137 = add nuw i64 %130, 1
  %138 = icmp eq i64 %137, %45
  br i1 %138, label %139, label %129, !llvm.loop !37

139:                                              ; preds = %129, %126, %109
  %140 = add nuw i64 %71, 1
  %141 = icmp eq i64 %140, %32
  br i1 %141, label %142, label %70, !llvm.loop !38

142:                                              ; preds = %139
  %143 = add nuw i64 %65, 1
  %144 = icmp eq i64 %143, %23
  br i1 %144, label %60, label %64, !llvm.loop !39

145:                                              ; preds = %26, %14
  ret void
}

; Function Attrs: nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable
define dso_local void @irkut_matmul.avx2.1(i32 noundef %0, i32 noundef %1, i32 noundef %2, ptr noalias nocapture noundef readonly %3, ptr noalias nocapture noundef readonly %4, ptr noalias nocapture noundef %5) #2 {
  %7 = sext i32 %0 to i64
  %8 = sext i32 %1 to i64
  %9 = sext i32 %2 to i64
  %10 = mul nsw i64 %9, %7
  %11 = icmp eq i64 %10, 0
  br i1 %11, label %14, label %12

12:                                               ; preds = %6
  %13 = shl i64 %10, 3
  tail call void @llvm.memset.p0.i64(ptr align 8 %5, i8 0, i64 %13, i1 false), !tbaa !5
  br label %14

14:                                               ; preds = %12, %6
  %15 = icmp eq i32 %0, 0
  %16 = icmp eq i32 %1, 0
  %17 = or i1 %15, %16
  %18 = icmp eq i32 %2, 0
  %19 = or i1 %17, %18
  br i1 %19, label %142, label %20

20:                                               ; preds = %14, %25
  %21 = phi i64 [ %22, %25 ], [ 0, %14 ]
  %22 = add nuw i64 %21, 64
  %23 = tail call i64 @llvm.umin.i64(i64 %22, i64 %7)
  %24 = icmp ult i64 %21, %7
  br i1 %24, label %27, label %25

25:                                               ; preds = %32, %20
  %26 = icmp ult i64 %22, %7
  br i1 %26, label %20, label %142, !llvm.loop !40

27:                                               ; preds = %20, %32
  %28 = phi i64 [ %29, %32 ], [ 0, %20 ]
  %29 = add nuw i64 %28, 64
  %30 = tail call i64 @llvm.umin.i64(i64 %29, i64 %8)
  %31 = icmp ult i64 %28, %8
  br i1 %31, label %34, label %32

32:                                               ; preds = %58, %27
  %33 = icmp ult i64 %29, %8
  br i1 %33, label %27, label %25, !llvm.loop !41

34:                                               ; preds = %27, %58
  %35 = phi i64 [ %60, %58 ], [ 0, %27 ]
  %36 = phi i64 [ %43, %58 ], [ 0, %27 ]
  %37 = add i64 %36, 64
  %38 = tail call i64 @llvm.umin.i64(i64 %37, i64 %9)
  %39 = or disjoint i64 %36, 1
  %40 = tail call i64 @llvm.umax.i64(i64 %38, i64 %39)
  %41 = shl i64 %35, 6
  %42 = sub i64 %40, %41
  %43 = add nuw i64 %36, 64
  %44 = tail call i64 @llvm.umin.i64(i64 %43, i64 %9)
  %45 = icmp ult i64 %36, %9
  br i1 %45, label %46, label %58

46:                                               ; preds = %34
  %47 = icmp ult i64 %42, 4
  %48 = icmp ult i64 %42, 16
  %49 = and i64 %40, 15
  %50 = sub i64 %42, %49
  %51 = icmp eq i64 %49, 0
  %52 = add i64 %36, %50
  %53 = icmp ult i64 %49, 4
  %54 = and i64 %40, 3
  %55 = sub i64 %42, %54
  %56 = add i64 %36, %55
  %57 = icmp eq i64 %54, 0
  br label %61

58:                                               ; preds = %139, %34
  %59 = icmp ult i64 %43, %9
  %60 = add i64 %35, 1
  br i1 %59, label %34, label %32, !llvm.loop !42

61:                                               ; preds = %46, %139
  %62 = phi i64 [ %140, %139 ], [ %21, %46 ]
  %63 = mul i64 %62, %8
  %64 = getelementptr double, ptr %3, i64 %63
  %65 = mul i64 %62, %9
  %66 = getelementptr double, ptr %5, i64 %65
  br label %67

67:                                               ; preds = %136, %61
  %68 = phi i64 [ %28, %61 ], [ %137, %136 ]
  %69 = getelementptr double, ptr %64, i64 %68
  %70 = load double, ptr %69, align 8, !tbaa !5
  %71 = mul i64 %68, %9
  %72 = getelementptr double, ptr %4, i64 %71
  br i1 %47, label %124, label %73

73:                                               ; preds = %67
  br i1 %48, label %108, label %74

74:                                               ; preds = %73
  %75 = insertelement <4 x double> poison, double %70, i64 0
  %76 = shufflevector <4 x double> %75, <4 x double> poison, <4 x i32> zeroinitializer
  br label %77

77:                                               ; preds = %77, %74
  %78 = phi i64 [ 0, %74 ], [ %104, %77 ]
  %79 = add i64 %36, %78
  %80 = getelementptr double, ptr %72, i64 %79
  %81 = getelementptr i8, ptr %80, i64 32
  %82 = getelementptr i8, ptr %80, i64 64
  %83 = getelementptr i8, ptr %80, i64 96
  %84 = load <4 x double>, ptr %80, align 8, !tbaa !5
  %85 = load <4 x double>, ptr %81, align 8, !tbaa !5
  %86 = load <4 x double>, ptr %82, align 8, !tbaa !5
  %87 = load <4 x double>, ptr %83, align 8, !tbaa !5
  %88 = fmul <4 x double> %76, %84
  %89 = fmul <4 x double> %76, %85
  %90 = fmul <4 x double> %76, %86
  %91 = fmul <4 x double> %76, %87
  %92 = getelementptr double, ptr %66, i64 %79
  %93 = getelementptr i8, ptr %92, i64 32
  %94 = getelementptr i8, ptr %92, i64 64
  %95 = getelementptr i8, ptr %92, i64 96
  %96 = load <4 x double>, ptr %92, align 8, !tbaa !5
  %97 = load <4 x double>, ptr %93, align 8, !tbaa !5
  %98 = load <4 x double>, ptr %94, align 8, !tbaa !5
  %99 = load <4 x double>, ptr %95, align 8, !tbaa !5
  %100 = fadd <4 x double> %96, %88
  %101 = fadd <4 x double> %97, %89
  %102 = fadd <4 x double> %98, %90
  %103 = fadd <4 x double> %99, %91
  store <4 x double> %100, ptr %92, align 8, !tbaa !5
  store <4 x double> %101, ptr %93, align 8, !tbaa !5
  store <4 x double> %102, ptr %94, align 8, !tbaa !5
  store <4 x double> %103, ptr %95, align 8, !tbaa !5
  %104 = add nuw i64 %78, 16
  %105 = icmp eq i64 %104, %50
  br i1 %105, label %106, label %77, !llvm.loop !43

106:                                              ; preds = %77
  br i1 %51, label %136, label %107

107:                                              ; preds = %106
  br i1 %53, label %124, label %108

108:                                              ; preds = %73, %107
  %109 = phi i64 [ %50, %107 ], [ 0, %73 ]
  %110 = insertelement <4 x double> poison, double %70, i64 0
  %111 = shufflevector <4 x double> %110, <4 x double> poison, <4 x i32> zeroinitializer
  br label %112

112:                                              ; preds = %112, %108
  %113 = phi i64 [ %109, %108 ], [ %121, %112 ]
  %114 = add i64 %36, %113
  %115 = getelementptr double, ptr %72, i64 %114
  %116 = load <4 x double>, ptr %115, align 8, !tbaa !5
  %117 = fmul <4 x double> %111, %116
  %118 = getelementptr double, ptr %66, i64 %114
  %119 = load <4 x double>, ptr %118, align 8, !tbaa !5
  %120 = fadd <4 x double> %119, %117
  store <4 x double> %120, ptr %118, align 8, !tbaa !5
  %121 = add nuw i64 %113, 4
  %122 = icmp eq i64 %121, %55
  br i1 %122, label %123, label %112, !llvm.loop !44

123:                                              ; preds = %112
  br i1 %57, label %136, label %124

124:                                              ; preds = %123, %67, %107
  %125 = phi i64 [ %36, %67 ], [ %52, %107 ], [ %56, %123 ]
  br label %126

126:                                              ; preds = %124, %126
  %127 = phi i64 [ %134, %126 ], [ %125, %124 ]
  %128 = getelementptr double, ptr %72, i64 %127
  %129 = load double, ptr %128, align 8, !tbaa !5
  %130 = fmul double %70, %129
  %131 = getelementptr double, ptr %66, i64 %127
  %132 = load double, ptr %131, align 8, !tbaa !5
  %133 = fadd double %132, %130
  store double %133, ptr %131, align 8, !tbaa !5
  %134 = add nuw i64 %127, 1
  %135 = icmp ult i64 %134, %44
  br i1 %135, label %126, label %136, !llvm.loop !45

136:                                              ; preds = %126, %123, %106
  %137 = add nuw i64 %68, 1
  %138 = icmp ult i64 %137, %30
  br i1 %138, label %67, label %139, !llvm.loop !46

139:                                              ; preds = %136
  %140 = add nuw i64 %62, 1
  %141 = icmp ult i64 %140, %23
  br i1 %141, label %61, label %58, !llvm.loop !47

142:                                              ; preds = %25, %14
  ret void
}

; Function Attrs: nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable
define dso_local void @irkut_matmul.default.2(i32 noundef %0, i32 noundef %1, i32 noundef %2, ptr noalias nocapture noundef readonly %3, ptr noalias nocapture noundef readonly %4, ptr noalias nocapture noundef %5) #3 {
  %7 = sext i32 %0 to i64
  %8 = sext i32 %1 to i64
  %9 = sext i32 %2 to i64
  %10 = mul nsw i64 %9, %7
  %11 = icmp eq i64 %10, 0
  br i1 %11, label %14, label %12

12:                                               ; preds = %6
  %13 = shl i64 %10, 3
  tail call void @llvm.memset.p0.i64(ptr align 8 %5, i8 0, i64 %13, i1 false), !tbaa !5
  br label %14

14:                                               ; preds = %12, %6
  %15 = icmp eq i32 %0, 0
  %16 = icmp eq i32 %1, 0
  %17 = or i1 %15, %16
  %18 = icmp eq i32 %2, 0
  %19 = or i1 %17, %18
  br i1 %19, label %106, label %20

20:                                               ; preds = %14, %25
  %21 = phi i64 [ %22, %25 ], [ 0, %14 ]
  %22 = add nuw i64 %21, 64
  %23 = tail call i64 @llvm.umin.i64(i64 %22, i64 %7)
  %24 = icmp ult i64 %21, %7
  br i1 %24, label %27, label %25

25:                                               ; preds = %32, %20
  %26 = icmp ult i64 %22, %7
  br i1 %26, label %20, label %106, !llvm.loop !48

27:                                               ; preds = %20, %32
  %28 = phi i64 [ %29, %32 ], [ 0, %20 ]
  %29 = add nuw i64 %28, 64
  %30 = tail call i64 @llvm.umin.i64(i64 %29, i64 %8)
  %31 = icmp ult i64 %28, %8
  br i1 %31, label %34, label %32

32:                                               ; preds = %52, %27
  %33 = icmp ult i64 %29, %8
  br i1 %33, label %27, label %25, !llvm.loop !49

34:                                               ; preds = %27, %52
  %35 = phi i64 [ %54, %52 ], [ 0, %27 ]
  %36 = phi i64 [ %43, %52 ], [ 0, %27 ]
  %37 = add i64 %36, 64
  %38 = tail call i64 @llvm.umin.i64(i64 %37, i64 %9)
  %39 = or disjoint i64 %36, 1
  %40 = tail call i64 @llvm.umax.i64(i64 %38, i64 %39)
  %41 = shl i64 %35, 6
  %42 = sub i64 %40, %41
  %43 = add nuw i64 %36, 64
  %44 = tail call i64 @llvm.umin.i64(i64 %43, i64 %9)
  %45 = icmp ult i64 %36, %9
  br i1 %45, label %46, label %52

46:                                               ; preds = %34
  %47 = icmp ult i64 %42, 4
  %48 = and i64 %40, 3
  %49 = sub i64 %42, %48
  %50 = add i64 %36, %49
  %51 = icmp eq i64 %48, 0
  br label %55

52:                                               ; preds = %103, %34
  %53 = icmp ult i64 %43, %9
  %54 = add i64 %35, 1
  br i1 %53, label %34, label %32, !llvm.loop !50

55:                                               ; preds = %46, %103
  %56 = phi i64 [ %104, %103 ], [ %21, %46 ]
  %57 = mul i64 %56, %8
  %58 = getelementptr double, ptr %3, i64 %57
  %59 = mul i64 %56, %9
  %60 = getelementptr double, ptr %5, i64 %59
  br label %61

61:                                               ; preds = %100, %55
  %62 = phi i64 [ %28, %55 ], [ %101, %100 ]
  %63 = getelementptr double, ptr %58, i64 %62
  %64 = load double, ptr %63, align 8, !tbaa !5
  %65 = mul i64 %62, %9
  %66 = getelementptr double, ptr %4, i64 %65
  br i1 %47, label %88, label %67

67:                                               ; preds = %61
  %68 = insertelement <2 x double> poison, double %64, i64 0
  %69 = shufflevector <2 x double> %68, <2 x double> poison, <2 x i32> zeroinitializer
  br label %70

70:                                               ; preds = %70, %67
  %71 = phi i64 [ 0, %67 ], [ %85, %70 ]
  %72 = add i64 %36, %71
  %73 = getelementptr double, ptr %66, i64 %72
  %74 = getelementptr i8, ptr %73, i64 16
  %75 = load <2 x double>, ptr %73, align 8, !tbaa !5
  %76 = load <2 x double>, ptr %74, align 8, !tbaa !5
  %77 = fmul <2 x double> %69, %75
  %78 = fmul <2 x double> %69, %76
  %79 = getelementptr double, ptr %60, i64 %72
  %80 = getelementptr i8, ptr %79, i64 16
  %81 = load <2 x double>, ptr %79, align 8, !tbaa !5
  %82 = load <2 x double>, ptr %80, align 8, !tbaa !5
  %83 = fadd <2 x double> %81, %77
  %84 = fadd <2 x double> %82, %78
  store <2 x double> %83, ptr %79, align 8, !tbaa !5
  store <2 x double> %84, ptr %80, align 8, !tbaa !5
  %85 = add nuw i64 %71, 4
  %86 = icmp eq i64 %85, %49
  br i1 %86, label %87, label %70, !llvm.loop !51

87:                                               ; preds = %70
  br i1 %51, label %100, label %88

88:                                               ; preds = %87, %61
  %89 = phi i64 [ %36, %61 ], [ %50, %87 ]
  br label %90

90:                                               ; preds = %88, %90
  %91 = phi i64 [ %98, %90 ], [ %89, %88 ]
  %92 = getelementptr double, ptr %66, i64 %91
  %93 = load double, ptr %92, align 8, !tbaa !5
  %94 = fmul double %64, %93
  %95 = getelementptr double, ptr %60, i64 %91
  %96 = load double, ptr %95, align 8, !tbaa !5
  %97 = fadd double %96, %94
  store double %97, ptr %95, align 8, !tbaa !5
  %98 = add nuw i64 %91, 1
  %99 = icmp ult i64 %98, %44
  br i1 %99, label %90, label %100, !llvm.loop !52

100:                                              ; preds = %90, %87
  %101 = add nuw i64 %62, 1
  %102 = icmp ult i64 %101, %30
  br i1 %102, label %61, label %103, !llvm.loop !53

103:                                              ; preds = %100
  %104 = add nuw i64 %56, 1
  %105 = icmp ult i64 %104, %23
  br i1 %105, label %55, label %52, !llvm.loop !54

106:                                              ; preds = %25, %14
  ret void
}

define weak_odr ptr @irkut_matmul.resolver() comdat {
  tail call void @__cpu_indicator_init()
  %1 = load i32, ptr getelementptr inbounds (i8, ptr @__cpu_model, i64 12), align 4
  %2 = and i32 %1, 32768
  %3 = icmp eq i32 %2, 0
  %4 = and i32 %1, 1024
  %5 = icmp eq i32 %4, 0
  %6 = select i1 %5, ptr @irkut_matmul.default.2, ptr @irkut_matmul.avx2.1
  %7 = select i1 %3, ptr %6, ptr @irkut_matmul.avx512f.0
  ret ptr %7
}

; Function Attrs: nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable
define dso_local void @irkut_laplacian.avx512f.0(i32 noundef %0, i32 noundef %1, ptr noalias nocapture noundef readonly %2, ptr nocapture noundef readonly %3, ptr nocapture noundef readonly %4, ptr noalias nocapture noundef %5) #1 {
  %7 = icmp sgt i32 %0, 0
  br i1 %7, label %8, label %11

8:                                                ; preds = %6
  %9 = zext nneg i32 %0 to i64
  %10 = shl nuw nsw i64 %9, 3
  tail call void @llvm.memset.p0.i64(ptr align 8 %5, i8 0, i64 %10, i1 false), !tbaa !5
  br label %11

11:                                               ; preds = %8, %6
  %12 = icmp sgt i32 %1, 0
  br i1 %12, label %13, label %169

13:                                               ; preds = %11
  %14 = sext i32 %0 to i64
  %15 = icmp eq i32 %0, 0
  br i1 %15, label %169, label %16

16:                                               ; preds = %13
  %17 = zext nneg i32 %1 to i64
  br label %18

18:                                               ; preds = %16, %28
  %19 = phi i64 [ 0, %16 ], [ %29, %28 ]
  %20 = phi i64 [ 1, %16 ], [ %24, %28 ]
  %21 = getelementptr inbounds i32, ptr %3, i64 %19
  %22 = load i32, ptr %21, align 4, !tbaa !55
  %23 = sext i32 %22 to i64
  %24 = mul i64 %20, %23
  %25 = icmp ult i32 %22, 2
  %26 = icmp eq i64 %20, 0
  %27 = select i1 %25, i1 true, i1 %26
  br i1 %27, label %28, label %31

28:                                               ; preds = %166, %18
  %29 = add nuw nsw i64 %19, 1
  %30 = icmp eq i64 %29, %17
  br i1 %30, label %169, label %18, !llvm.loop !57

31:                                               ; preds = %18
  %32 = getelementptr inbounds double, ptr %4, i64 %19
  %33 = load double, ptr %32, align 8, !tbaa !5
  %34 = icmp ult i64 %20, 4
  %35 = icmp ult i64 %20, 32
  %36 = and i64 %20, -32
  %37 = insertelement <8 x double> poison, double %33, i64 0
  %38 = shufflevector <8 x double> %37, <8 x double> poison, <8 x i32> zeroinitializer
  %39 = icmp eq i64 %20, %36
  %40 = and i64 %20, 28
  %41 = icmp eq i64 %40, 0
  %42 = and i64 %20, -4
  %43 = insertelement <4 x double> poison, double %33, i64 0
  %44 = shufflevector <4 x double> %43, <4 x double> poison, <4 x i32> zeroinitializer
  %45 = icmp eq i64 %20, %42
  br label %46

46:                                               ; preds = %166, %31
  %47 = phi i64 [ 0, %31 ], [ %167, %166 ]
  %48 = getelementptr double, ptr %2, i64 %47
  br label %49

49:                                               ; preds = %164, %46
  %50 = phi i64 [ 0, %46 ], [ %53, %164 ]
  %51 = mul i64 %50, %20
  %52 = add i64 %51, %47
  %53 = add nuw i64 %50, 1
  %54 = icmp eq i64 %53, %23
  %55 = select i1 %54, i64 0, i64 %53
  %56 = mul i64 %55, %20
  %57 = icmp eq i64 %50, 0
  %58 = select i1 %57, i64 %23, i64 %50
  %59 = add i64 %58, -1
  %60 = mul i64 %59, %20
  %61 = getelementptr double, ptr %48, i64 %56
  %62 = getelementptr double, ptr %48, i64 %60
  br i1 %34, label %144, label %63

63:                                               ; preds = %49
  br i1 %35, label %123, label %64

64:                                               ; preds = %63, %64
  %65 = phi i64 [ %119, %64 ], [ 0, %63 ]
  %66 = add i64 %52, %65
  %67 = getelementptr inbounds double, ptr %2, i64 %66
  %68 = getelementptr inbounds i8, ptr %67, i64 64
  %69 = getelementptr inbounds i8, ptr %67, i64 128
  %70 = getelementptr inbounds i8, ptr %67, i64 192
  %71 = load <8 x double>, ptr %67, align 8, !tbaa !5
  %72 = load <8 x double>, ptr %68, align 8, !tbaa !5
  %73 = load <8 x double>, ptr %69, align 8, !tbaa !5
  %74 = load <8 x double>, ptr %70, align 8, !tbaa !5
  %75 = getelementptr double, ptr %61, i64 %65
  %76 = getelementptr i8, ptr %75, i64 64
  %77 = getelementptr i8, ptr %75, i64 128
  %78 = getelementptr i8, ptr %75, i64 192
  %79 = load <8 x double>, ptr %75, align 8, !tbaa !5
  %80 = load <8 x double>, ptr %76, align 8, !tbaa !5
  %81 = load <8 x double>, ptr %77, align 8, !tbaa !5
  %82 = load <8 x double>, ptr %78, align 8, !tbaa !5
  %83 = fsub <8 x double> %79, %71
  %84 = fsub <8 x double> %80, %72
  %85 = fsub <8 x double> %81, %73
  %86 = fsub <8 x double> %82, %74
  %87 = getelementptr double, ptr %62, i64 %65
  %88 = getelementptr i8, ptr %87, i64 64
  %89 = getelementptr i8, ptr %87, i64 128
  %90 = getelementptr i8, ptr %87, i64 192
  %91 = load <8 x double>, ptr %87, align 8, !tbaa !5
  %92 = load <8 x double>, ptr %88, align 8, !tbaa !5
  %93 = load <8 x double>, ptr %89, align 8, !tbaa !5
  %94 = load <8 x double>, ptr %90, align 8, !tbaa !5
  %95 = fsub <8 x double> %91, %71
  %96 = fsub <8 x double> %92, %72
  %97 = fsub <8 x double> %93, %73
  %98 = fsub <8 x double> %94, %74
  %99 = fadd <8 x double> %83, %95
  %100 = fadd <8 x double> %84, %96
  %101 = fadd <8 x double> %85, %97
  %102 = fadd <8 x double> %86, %98
  %103 = fmul <8 x double> %38, %99
  %104 = fmul <8 x double> %38, %100
  %105 = fmul <8 x double> %38, %101
  %106 = fmul <8 x double> %38, %102
  %107 = getelementptr inbounds double, ptr %5, i64 %66
  %108 = getelementptr inbounds i8, ptr %107, i64 64
  %109 = getelementptr inbounds i8, ptr %107, i64 128
  %110 = getelementptr inbounds i8, ptr %107, i64 192
  %111 = load <8 x double>, ptr %107, align 8, !tbaa !5
  %112 = load <8 x double>, ptr %108, align 8, !tbaa !5
  %113 = load <8 x double>, ptr %109, align 8, !tbaa !5
  %114 = load <8 x double>, ptr %110, align 8, !tbaa !5
  %115 = fadd <8 x double> %111, %103
  %116 = fadd <8 x double> %112, %104
  %117 = fadd <8 x double> %113, %105
  %118 = fadd <8 x double> %114, %106
  store <8 x double> %115, ptr %107, align 8, !tbaa !5
  store <8 x double> %116, ptr %108, align 8, !tbaa !5
  store <8 x double> %117, ptr %109, align 8, !tbaa !5
  store <8 x double> %118, ptr %110, align 8, !tbaa !5
  %119 = add nuw i64 %65, 32
  %120 = icmp eq i64 %119, %36
  br i1 %120, label %121, label %64, !llvm.loop !58

121:                                              ; preds = %64
  br i1 %39, label %164, label %122

122:                                              ; preds = %121
  br i1 %41, label %144, label %123

123:                                              ; preds = %63, %122
  %124 = phi i64 [ %36, %122 ], [ 0, %63 ]
  br label %125

125:                                              ; preds = %125, %123
  %126 = phi i64 [ %124, %123 ], [ %141, %125 ]
  %127 = add i64 %52, %126
  %128 = getelementptr inbounds double, ptr %2, i64 %127
  %129 = load <4 x double>, ptr %128, align 8, !tbaa !5
  %130 = getelementptr double, ptr %61, i64 %126
  %131 = load <4 x double>, ptr %130, align 8, !tbaa !5
  %132 = fsub <4 x double> %131, %129
  %133 = getelementptr double, ptr %62, i64 %126
  %134 = load <4 x double>, ptr %133, align 8, !tbaa !5
  %135 = fsub <4 x double> %134, %129
  %136 = fadd <4 x double> %132, %135
  %137 = fmul <4 x double> %44, %136
  %138 = getelementptr inbounds double, ptr %5, i64 %127
  %139 = load <4 x double>, ptr %138, align 8, !tbaa !5
  %140 = fadd <4 x double> %139, %137
  store <4 x double> %140, ptr %138, align 8, !tbaa !5
  %141 = add nuw i64 %126, 4
  %142 = icmp eq i64 %141, %42
  br i1 %142, label %143, label %125, !llvm.loop !59

143:                                              ; preds = %125
  br i1 %45, label %164, label %144

144:                                              ; preds = %143, %49, %122
  %145 = phi i64 [ 0, %49 ], [ %36, %122 ], [ %42, %143 ]
  br label %146

146:                                              ; preds = %144, %146
  %147 = phi i64 [ %162, %146 ], [ %145, %144 ]
  %148 = add i64 %52, %147
  %149 = getelementptr inbounds double, ptr %2, i64 %148
  %150 = load double, ptr %149, align 8, !tbaa !5
  %151 = getelementptr double, ptr %61, i64 %147
  %152 = load double, ptr %151, align 8, !tbaa !5
  %153 = fsub double %152, %150
  %154 = getelementptr double, ptr %62, i64 %147
  %155 = load double, ptr %154, align 8, !tbaa !5
  %156 = fsub double %155, %150
  %157 = fadd double %153, %156
  %158 = fmul double %33, %157
  %159 = getelementptr inbounds double, ptr %5, i64 %148
  %160 = load double, ptr %159, align 8, !tbaa !5
  %161 = fadd double %160, %158
  store double %161, ptr %159, align 8, !tbaa !5
  %162 = add nuw i64 %147, 1
  %163 = icmp eq i64 %162, %20
  br i1 %163, label %164, label %146, !llvm.loop !60

164:                                              ; preds = %146, %143, %121
  %165 = icmp eq i64 %53, %23
  br i1 %165, label %166, label %49, !llvm.loop !61

166:                                              ; preds = %164
  %167 = add i64 %47, %24
  %168 = icmp ult i64 %167, %14
  br i1 %168, label %46, label %28, !llvm.loop !62

169:                                              ; preds = %28, %13, %11
  ret void
}

; Function Attrs: nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable
define dso_local void @irkut_laplacian.avx2.1(i32 noundef %0, i32 noundef %1, ptr noalias nocapture noundef readonly %2, ptr nocapture noundef readonly %3, ptr nocapture noundef readonly %4, ptr noalias nocapture noundef %5) #2 {
  %7 = icmp sgt i32 %0, 0
  br i1 %7, label %8, label %11

8:                                                ; preds = %6
  %9 = zext nneg i32 %0 to i64
  %10 = shl nuw nsw i64 %9, 3
  tail call void @llvm.memset.p0.i64(ptr align 8 %5, i8 0, i64 %10, i1 false), !tbaa !5
  br label %11

11:                                               ; preds = %8, %6
  %12 = icmp sgt i32 %1, 0
  br i1 %12, label %13, label %169

13:                                               ; preds = %11
  %14 = sext i32 %0 to i64
  %15 = icmp eq i32 %0, 0
  br i1 %15, label %169, label %16

16:                                               ; preds = %13
  %17 = zext nneg i32 %1 to i64
  br label %18

18:                                               ; preds = %16, %28
  %19 = phi i64 [ 0, %16 ], [ %29, %28 ]
  %20 = phi i64 [ 1, %16 ], [ %24, %28 ]
  %21 = getelementptr inbounds i32, ptr %3, i64 %19
  %22 = load i32, ptr %21, align 4, !tbaa !55
  %23 = sext i32 %22 to i64
  %24 = mul i64 %20, %23
  %25 = icmp ult i32 %22, 2
  %26 = icmp eq i64 %20, 0
  %27 = select i1 %25, i1 true, i1 %26
  br i1 %27, label %28, label %31

28:                                               ; preds = %166, %18
  %29 = add nuw nsw i64 %19, 1
  %30 = icmp eq i64 %29, %17
  br i1 %30, label %169, label %18, !llvm.loop !63

31:                                               ; preds = %18
  %32 = getelementptr inbounds double, ptr %4, i64 %19
  %33 = load double, ptr %32, align 8, !tbaa !5
  %34 = icmp ult i64 %20, 4
  %35 = icmp ult i64 %20, 16
  %36 = and i64 %20, -16
  %37 = insertelement <4 x double> poison, double %33, i64 0
  %38 = shufflevector <4 x double> %37, <4 x double> poison, <4 x i32> zeroinitializer
  %39 = icmp eq i64 %20, %36
  %40 = and i64 %20, 12
  %41 = icmp eq i64 %40, 0
  %42 = and i64 %20, -4
  %43 = insertelement <4 x double> poison, double %33, i64 0
  %44 = shufflevector <4 x double> %43, <4 x double> poison, <4 x i32> zeroinitializer
  %45 = icmp eq i64 %20, %42
  br label %46

46:                                               ; preds = %166, %31
  %47 = phi i64 [ 0, %31 ], [ %167, %166 ]
  %48 = getelementptr double, ptr %2, i64 %47
  br label %49

49:                                               ; preds = %164, %46
  %50 = phi i64 [ 0, %46 ], [ %53, %164 ]
  %51 = mul i64 %50, %20
  %52 = add i64 %51, %47
  %53 = add nuw i64 %50, 1
  %54 = icmp eq i64 %53, %23
  %55 = select i1 %54, i64 0, i64 %53
  %56 = mul i64 %55, %20
  %57 = icmp eq i64 %50, 0
  %58 = select i1 %57, i64 %23, i64 %50
  %59 = add i64 %58, -1
  %60 = mul i64 %59, %20
  %61 = getelementptr double, ptr %48, i64 %56
  %62 = getelementptr double, ptr %48, i64 %60
  br i1 %34, label %144, label %63

63:                                               ; preds = %49
  br i1 %35, label %123, label %64

64:                                               ; preds = %63, %64
  %65 = phi i64 [ %119, %64 ], [ 0, %63 ]
  %66 = add i64 %52, %65
  %67 = getelementptr inbounds double, ptr %2, i64 %66
  %68 = getelementptr inbounds i8, ptr %67, i64 32
  %69 = getelementptr inbounds i8, ptr %67, i64 64
  %70 = getelementptr inbounds i8, ptr %67, i64 96
  %71 = load <4 x double>, ptr %67, align 8, !tbaa !5
  %72 = load <4 x double>, ptr %68, align 8, !tbaa !5
  %73 = load <4 x double>, ptr %69, align 8, !tbaa !5
  %74 = load <4 x double>, ptr %70, align 8, !tbaa !5
  %75 = getelementptr double, ptr %61, i64 %65
  %76 = getelementptr i8, ptr %75, i64 32
  %77 = getelementptr i8, ptr %75, i64 64
  %78 = getelementptr i8, ptr %75, i64 96
  %79 = load <4 x double>, ptr %75, align 8, !tbaa !5
  %80 = load <4 x double>, ptr %76, align 8, !tbaa !5
  %81 = load <4 x double>, ptr %77, align 8, !tbaa !5
  %82 = load <4 x double>, ptr %78, align 8, !tbaa !5
  %83 = fsub <4 x double> %79, %71
  %84 = fsub <4 x double> %80, %72
  %85 = fsub <4 x double> %81, %73
  %86 = fsub <4 x double> %82, %74
  %87 = getelementptr double, ptr %62, i64 %65
  %88 = getelementptr i8, ptr %87, i64 32
  %89 = getelementptr i8, ptr %87, i64 64
  %90 = getelementptr i8, ptr %87, i64 96
  %91 = load <4 x double>, ptr %87, align 8, !tbaa !5
  %92 = load <4 x double>, ptr %88, align 8, !tbaa !5
  %93 = load <4 x double>, ptr %89, align 8, !tbaa !5
  %94 = load <4 x double>, ptr %90, align 8, !tbaa !5
  %95 = fsub <4 x double> %91, %71
  %96 = fsub <4 x double> %92, %72
  %97 = fsub <4 x double> %93, %73
  %98 = fsub <4 x double> %94, %74
  %99 = fadd <4 x double> %83, %95
  %100 = fadd <4 x double> %84, %96
  %101 = fadd <4 x double> %85, %97
  %102 = fadd <4 x double> %86, %98
  %103 = fmul <4 x double> %38, %99
  %104 = fmul <4 x double> %38, %100
  %105 = fmul <4 x double> %38, %101
  %106 = fmul <4 x double> %38, %102
  %107 = getelementptr inbounds double, ptr %5, i64 %66
  %108 = getelementptr inbounds i8, ptr %107, i64 32
  %109 = getelementptr inbounds i8, ptr %107, i64 64
  %110 = getelementptr inbounds i8, ptr %107, i64 96
  %111 = load <4 x double>, ptr %107, align 8, !tbaa !5
  %112 = load <4 x double>, ptr %108, align 8, !tbaa !5
  %113 = load <4 x double>, ptr %109, align 8, !tbaa !5
  %114 = load <4 x double>, ptr %110, align 8, !tbaa !5
  %115 = fadd <4 x double> %111, %103
  %116 = fadd <4 x double> %112, %104
  %117 = fadd <4 x double> %113, %105
  %118 = fadd <4 x double> %114, %106
  store <4 x double> %115, ptr %107, align 8, !tbaa !5
  store <4 x double> %116, ptr %108, align 8, !tbaa !5
  store <4 x double> %117, ptr %109, align 8, !tbaa !5
  store <4 x double> %118, ptr %110, align 8, !tbaa !5
  %119 = add nuw i64 %65, 16
  %120 = icmp eq i64 %119, %36
  br i1 %120, label %121, label %64, !llvm.loop !64

121:                                              ; preds = %64
  br i1 %39, label %164, label %122

122:                                              ; preds = %121
  br i1 %41, label %144, label %123

123:                                              ; preds = %63, %122
  %124 = phi i64 [ %36, %122 ], [ 0, %63 ]
  br label %125

125:                                              ; preds = %125, %123
  %126 = phi i64 [ %124, %123 ], [ %141, %125 ]
  %127 = add i64 %52, %126
  %128 = getelementptr inbounds double, ptr %2, i64 %127
  %129 = load <4 x double>, ptr %128, align 8, !tbaa !5
  %130 = getelementptr double, ptr %61, i64 %126
  %131 = load <4 x double>, ptr %130, align 8, !tbaa !5
  %132 = fsub <4 x double> %131, %129
  %133 = getelementptr double, ptr %62, i64 %126
  %134 = load <4 x double>, ptr %133, align 8, !tbaa !5
  %135 = fsub <4 x double> %134, %129
  %136 = fadd <4 x double> %132, %135
  %137 = fmul <4 x double> %44, %136
  %138 = getelementptr inbounds double, ptr %5, i64 %127
  %139 = load <4 x double>, ptr %138, align 8, !tbaa !5
  %140 = fadd <4 x double> %139, %137
  store <4 x double> %140, ptr %138, align 8, !tbaa !5
  %141 = add nuw i64 %126, 4
  %142 = icmp eq i64 %141, %42
  br i1 %142, label %143, label %125, !llvm.loop !65

143:                                              ; preds = %125
  br i1 %45, label %164, label %144

144:                                              ; preds = %143, %49, %122
  %145 = phi i64 [ 0, %49 ], [ %36, %122 ], [ %42, %143 ]
  br label %146

146:                                              ; preds = %144, %146
  %147 = phi i64 [ %162, %146 ], [ %145, %144 ]
  %148 = add i64 %52, %147
  %149 = getelementptr inbounds double, ptr %2, i64 %148
  %150 = load double, ptr %149, align 8, !tbaa !5
  %151 = getelementptr double, ptr %61, i64 %147
  %152 = load double, ptr %151, align 8, !tbaa !5
  %153 = fsub double %152, %150
  %154 = getelementptr double, ptr %62, i64 %147
  %155 = load double, ptr %154, align 8, !tbaa !5
  %156 = fsub double %155, %150
  %157 = fadd double %153, %156
  %158 = fmul double %33, %157
  %159 = getelementptr inbounds double, ptr %5, i64 %148
  %160 = load double, ptr %159, align 8, !tbaa !5
  %161 = fadd double %160, %158
  store double %161, ptr %159, align 8, !tbaa !5
  %162 = add nuw i64 %147, 1
  %163 = icmp eq i64 %162, %20
  br i1 %163, label %164, label %146, !llvm.loop !66

164:                                              ; preds = %146, %143, %121
  %165 = icmp eq i64 %53, %23
  br i1 %165, label %166, label %49, !llvm.loop !67

166:                                              ; preds = %164
  %167 = add i64 %47, %24
  %168 = icmp ult i64 %167, %14
  br i1 %168, label %46, label %28, !llvm.loop !68

169:                                              ; preds = %28, %13, %11
  ret void
}

; Function Attrs: nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable
define dso_local void @irkut_laplacian.default.2(i32 noundef %0, i32 noundef %1, ptr noalias nocapture noundef readonly %2, ptr nocapture noundef readonly %3, ptr nocapture noundef readonly %4, ptr noalias nocapture noundef %5) #3 {
  %7 = icmp sgt i32 %0, 0
  br i1 %7, label %8, label %11

8:                                                ; preds = %6
  %9 = zext nneg i32 %0 to i64
  %10 = shl nuw nsw i64 %9, 3
  tail call void @llvm.memset.p0.i64(ptr align 8 %5, i8 0, i64 %10, i1 false), !tbaa !5
  br label %11

11:                                               ; preds = %8, %6
  %12 = icmp sgt i32 %1, 0
  br i1 %12, label %13, label %113

13:                                               ; preds = %11
  %14 = sext i32 %0 to i64
  %15 = icmp eq i32 %0, 0
  br i1 %15, label %113, label %16

16:                                               ; preds = %13
  %17 = zext nneg i32 %1 to i64
  br label %18

18:                                               ; preds = %16, %28
  %19 = phi i64 [ 0, %16 ], [ %29, %28 ]
  %20 = phi i64 [ 1, %16 ], [ %24, %28 ]
  %21 = getelementptr inbounds i32, ptr %3, i64 %19
  %22 = load i32, ptr %21, align 4, !tbaa !55
  %23 = sext i32 %22 to i64
  %24 = mul i64 %20, %23
  %25 = icmp ult i32 %22, 2
  %26 = icmp eq i64 %20, 0
  %27 = select i1 %25, i1 true, i1 %26
  br i1 %27, label %28, label %31

28:                                               ; preds = %110, %18
  %29 = add nuw nsw i64 %19, 1
  %30 = icmp eq i64 %29, %17
  br i1 %30, label %113, label %18, !llvm.loop !69

31:                                               ; preds = %18
  %32 = getelementptr inbounds double, ptr %4, i64 %19
  %33 = load double, ptr %32, align 8, !tbaa !5
  %34 = icmp ult i64 %20, 4
  %35 = and i64 %20, -4
  %36 = insertelement <2 x double> poison, double %33, i64 0
  %37 = shufflevector <2 x double> %36, <2 x double> poison, <2 x i32> zeroinitializer
  %38 = icmp eq i64 %20, %35
  br label %39

39:                                               ; preds = %110, %31
  %40 = phi i64 [ 0, %31 ], [ %111, %110 ]
  %41 = getelementptr double, ptr %2, i64 %40
  br label %42

42:                                               ; preds = %108, %39
  %43 = phi i64 [ 0, %39 ], [ %46, %108 ]
  %44 = mul i64 %43, %20
  %45 = add i64 %44, %40
  %46 = add nuw i64 %43, 1
  %47 = icmp eq i64 %46, %23
  %48 = select i1 %47, i64 0, i64 %46
  %49 = mul i64 %48, %20
  %50 = icmp eq i64 %43, 0
  %51 = select i1 %50, i64 %23, i64 %43
  %52 = add i64 %51, -1
  %53 = mul i64 %52, %20
  %54 = getelementptr double, ptr %41, i64 %49
  %55 = getelementptr double, ptr %41, i64 %53
  br i1 %34, label %88, label %56

56:                                               ; preds = %42, %56
  %57 = phi i64 [ %85, %56 ], [ 0, %42 ]
  %58 = add i64 %45, %57
  %59 = getelementptr inbounds double, ptr %2, i64 %58
  %60 = getelementptr inbounds i8, ptr %59, i64 16
  %61 = load <2 x double>, ptr %59, align 8, !tbaa !5
  %62 = load <2 x double>, ptr %60, align 8, !tbaa !5
  %63 = getelementptr double, ptr %54, i64 %57
  %64 = getelementptr i8, ptr %63, i64 16
  %65 = load <2 x double>, ptr %63, align 8, !tbaa !5
  %66 = load <2 x double>, ptr %64, align 8, !tbaa !5
  %67 = fsub <2 x double> %65, %61
  %68 = fsub <2 x double> %66, %62
  %69 = getelementptr double, ptr %55, i64 %57
  %70 = getelementptr i8, ptr %69, i64 16
  %71 = load <2 x double>, ptr %69, align 8, !tbaa !5
  %72 = load <2 x double>, ptr %70, align 8, !tbaa !5
  %73 = fsub <2 x double> %71, %61
  %74 = fsub <2 x double> %72, %62
  %75 = fadd <2 x double> %67, %73
  %76 = fadd <2 x double> %68, %74
  %77 = fmul <2 x double> %37, %75
  %78 = fmul <2 x double> %37, %76
  %79 = getelementptr inbounds double, ptr %5, i64 %58
  %80 = getelementptr inbounds i8, ptr %79, i64 16
  %81 = load <2 x double>, ptr %79, align 8, !tbaa !5
  %82 = load <2 x double>, ptr %80, align 8, !tbaa !5
  %83 = fadd <2 x double> %81, %77
  %84 = fadd <2 x double> %82, %78
  store <2 x double> %83, ptr %79, align 8, !tbaa !5
  store <2 x double> %84, ptr %80, align 8, !tbaa !5
  %85 = add nuw i64 %57, 4
  %86 = icmp eq i64 %85, %35
  br i1 %86, label %87, label %56, !llvm.loop !70

87:                                               ; preds = %56
  br i1 %38, label %108, label %88

88:                                               ; preds = %87, %42
  %89 = phi i64 [ 0, %42 ], [ %35, %87 ]
  br label %90

90:                                               ; preds = %88, %90
  %91 = phi i64 [ %106, %90 ], [ %89, %88 ]
  %92 = add i64 %45, %91
  %93 = getelementptr inbounds double, ptr %2, i64 %92
  %94 = load double, ptr %93, align 8, !tbaa !5
  %95 = getelementptr double, ptr %54, i64 %91
  %96 = load double, ptr %95, align 8, !tbaa !5
  %97 = fsub double %96, %94
  %98 = getelementptr double, ptr %55, i64 %91
  %99 = load double, ptr %98, align 8, !tbaa !5
  %100 = fsub double %99, %94
  %101 = fadd double %97, %100
  %102 = fmul double %33, %101
  %103 = getelementptr inbounds double, ptr %5, i64 %92
  %104 = load double, ptr %103, align 8, !tbaa !5
  %105 = fadd double %104, %102
  store double %105, ptr %103, align 8, !tbaa !5
  %106 = add nuw i64 %91, 1
  %107 = icmp eq i64 %106, %20
  br i1 %107, label %108, label %90, !llvm.loop !71

108:                                              ; preds = %90, %87
  %109 = icmp eq i64 %46, %23
  br i1 %109, label %110, label %42, !llvm.loop !72

110:                                              ; preds = %108
  %111 = add i64 %40, %24
  %112 = icmp ult i64 %111, %14
  br i1 %112, label %39, label %28, !llvm.loop !73

113:                                              ; preds = %28, %13, %11
  ret void
}

define weak_odr ptr @irkut_laplacian.resolver() comdat {
  tail call void @__cpu_indicator_init()
  %1 = load i32, ptr getelementptr inbounds (i8, ptr @__cpu_model, i64 12), align 4
  %2 = and i32 %1, 32768
  %3 = icmp eq i32 %2, 0
  %4 = and i32 %1, 1024
  %5 = icmp eq i32 %4, 0
  %6 = select i1 %5, ptr @irkut_laplacian.default.2, ptr @irkut_laplacian.avx2.1
  %7 = select i1 %3, ptr %6, ptr @irkut_laplacian.avx512f.0
  ret ptr %7
}

declare dso_local void @__cpu_indicator_init() local_unnamed_addr

; Function Attrs: nocallback nofree nosync nounwind speculatable willreturn memory(none)
declare i64 @llvm.umin.i64(i64, i64) #4

; Function Attrs: nocallback nofree nounwind willreturn memory(argmem: write)
declare void @llvm.memset.p0.i64(ptr nocapture writeonly, i8, i64, i1 immarg) #5

; Function Attrs: nocallback nofree nosync nounwind speculatable willreturn memory(none)
declare i64 @llvm.umax.i64(i64, i64) #4

attributes #0 = { mustprogress nofree norecurse nosync nounwind willreturn memory(none) uwtable "min-legal-vector-width"="0" "no-trapping-math"="true" "stack-protector-buffer-size"="8" "target-cpu"="x86-64" "target-features"="+cmov,+cx8,+fxsr,+mmx,+sse,+sse2,+x87" "tune-cpu"="generic" }
attributes #1 = { nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable "min-legal-vector-width"="0" "no-trapping-math"="true" "stack-protector-buffer-size"="8" "target-cpu"="x86-64" "target-features"="+avx,+avx2,+avx512f,+cmov,+crc32,+cx8,+evex512,+f16c,+fma,+fxsr,+mmx,+popcnt,+sse,+sse2,+sse3,+sse4.1,+sse4.2,+ssse3,+x87,+xsave" "tune-cpu"="generic" }
attributes #2 = { nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable "min-legal-vector-width"="0" "no-trapping-math"="true" "stack-protector-buffer-size"="8" "target-cpu"="x86-64" "target-features"="+avx,+avx2,+cmov,+crc32,+cx8,+fxsr,+mmx,+popcnt,+sse,+sse2,+sse3,+sse4.1,+sse4.2,+ssse3,+x87,+xsave" "tune-cpu"="generic" }
attributes #3 = { nofree norecurse nosync nounwind memory(argmem: readwrite) uwtable "min-legal-vector-width"="0" "no-trapping-math"="true" "stack-protector-buffer-size"="8" "target-cpu"="x86-64" "target-features"="+cmov,+cx8,+fxsr,+mmx,+sse,+sse2,+x87" "tune-cpu"="generic" }
attributes #4 = { nocallback nofree nosync nounwind speculatable willreturn memory(none) }
attributes #5 = { nocallback nofree nounwind willreturn memory(argmem: write) }

!llvm.module.flags = !{!0, !1, !2, !3}
!llvm.ident = !{!4}

!0 = !{i32 1, !"wchar_size", i32 4}
!1 = !{i32 8, !"PIC Level", i32 2}
!2 = !{i32 7, !"PIE Level", i32 2}
!3 = !{i32 7, !"uwtable", i32 2}
!4 = !{!"clang version 17.0.0 (https://github.com/swiftlang/llvm-project.git 10999b6d034fe318f3d56c83bddb6572593a8bb0)"}
!5 = !{!6, !6, i64 0}
!6 = !{!"double", !7, i64 0}
!7 = !{!"omnipotent char", !8, i64 0}
!8 = !{!"Simple C/C++ TBAA"}
!9 = distinct !{!9, !10, !11, !12}
!10 = !{!"llvm.loop.mustprogress"}
!11 = !{!"llvm.loop.isvectorized", i32 1}
!12 = !{!"llvm.loop.unroll.runtime.disable"}
!13 = distinct !{!13, !14}
!14 = !{!"llvm.loop.unroll.disable"}
!15 = distinct !{!15, !10, !11, !12}
!16 = distinct !{!16, !10, !11}
!17 = distinct !{!17, !10, !11, !12}
!18 = distinct !{!18, !14}
!19 = distinct !{!19, !10, !11, !12}
!20 = distinct !{!20, !10, !11}
!21 = distinct !{!21, !14}
!22 = distinct !{!22, !10, !11, !12}
!23 = distinct !{!23, !10, !11}
!24 = distinct !{!24, !10, !11, !12}
!25 = distinct !{!25, !10, !11, !12}
!26 = distinct !{!26, !10, !11}
!27 = distinct !{!27, !10, !11, !12}
!28 = distinct !{!28, !10, !11, !12}
!29 = distinct !{!29, !10, !11}
!30 = distinct !{!30, !10, !11, !12}
!31 = distinct !{!31, !10, !11}
!32 = distinct !{!32, !10}
!33 = distinct !{!33, !10}
!34 = distinct !{!34, !10}
!35 = distinct !{!35, !10, !11, !12}
!36 = distinct !{!36, !10, !11, !12}
!37 = distinct !{!37, !10, !12, !11}
!38 = distinct !{!38, !10}
!39 = distinct !{!39, !10}
!40 = distinct !{!40, !10}
!41 = distinct !{!41, !10}
!42 = distinct !{!42, !10}
!43 = distinct !{!43, !10, !11, !12}
!44 = distinct !{!44, !10, !11, !12}
!45 = distinct !{!45, !10, !12, !11}
!46 = distinct !{!46, !10}
!47 = distinct !{!47, !10}
!48 = distinct !{!48, !10}
!49 = distinct !{!49, !10}
!50 = distinct !{!50, !10}
!51 = distinct !{!51, !10, !11, !12}
!52 = distinct !{!52, !10, !12, !11}
!53 = distinct !{!53, !10}
!54 = distinct !{!54, !10}
!55 = !{!56, !56, i64 0}
!56 = !{!"int", !7, i64 0}
!57 = distinct !{!57, !10}
!58 = distinct !{!58, !10, !11, !12}
!59 = distinct !{!59, !10, !11, !12}
!60 = distinct !{!60, !10, !12, !11}
!61 = distinct !{!61, !10}
!62 = distinct !{!62, !10}
!63 = distinct !{!63, !10}
!64 = distinct !{!64, !10, !11, !12}
!65 = distinct !{!65, !10, !11, !12}
!66 = distinct !{!66, !10, !12, !11}
!67 = distinct !{!67, !10}
!68 = distinct !{!68, !10}
!69 = distinct !{!69, !10}
!70 = distinct !{!70, !10, !11, !12}
!71 = distinct !{!71, !10, !12, !11}
!72 = distinct !{!72, !10}
!73 = distinct !{!73, !10}
