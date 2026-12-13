package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ЦветовойПрофильВидео {
 private final String range,matrix,primaries,transfer,mastering;private final int maxCLL,maxFALL;
 public ЦветовойПрофильВидео(String range,String matrix,String primaries,String transfer,String mastering,int maxCLL,int maxFALL){this.range=valid(range);this.matrix=valid(matrix);this.primaries=valid(primaries);this.transfer=valid(transfer);this.mastering=valid(mastering);if(maxCLL< -1||maxFALL< -1)throw new IllegalArgumentException("Метаданные HDR");this.maxCLL=maxCLL;this.maxFALL=maxFALL;}
 private static String valid(String s){if(s==null||s.length()>4096)throw new IllegalArgumentException("Цветовой профиль");return s;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ЦветовойПрофильВидео sdr_bt709(){return new ЦветовойПрофильВидео("tv","bt709","bt709","bt709","",-1,-1);}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ЦветовойПрофильВидео hdr10(){return new ЦветовойПрофильВидео("tv","bt2020nc","bt2020","smpte2084","",-1,-1);}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ЦветовойПрофильВидео hlg(){return new ЦветовойПрофильВидео("tv","bt2020nc","bt2020","arib-std-b67","",-1,-1);}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ЦветовойПрофильВидео неизвестный(){return new ЦветовойПрофильВидео("unknown","unknown","unknown","unknown","",-1,-1);}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String диапазон(){return range;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String матрица(){return matrix;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String основные_цвета(){return primaries;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String функция_передачи(){return transfer;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String мастеринг(){return mastering;}
 public int maxCLL(){return maxCLL;} public int maxFALL(){return maxFALL;} public boolean hdr(){return transfer.equals("smpte2084")||transfer.equals("arib-std-b67");}
}
