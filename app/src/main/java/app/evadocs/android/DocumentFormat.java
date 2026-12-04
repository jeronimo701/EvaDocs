package app.evadocs.android;

import java.util.Locale;

final class DocumentFormat {
    static String detect(String displayName,String uriName,String intentType,String providerType){
        for(String name:new String[]{displayName,uriName}){
            String kind=byName(name);
            if(!kind.isEmpty())return kind;
        }
        String kind=byMime(intentType);
        return kind.isEmpty()?byMime(providerType):kind;
    }
    private static String byName(String name){
        if(name==null)return "";
        String n=name.toLowerCase(Locale.ROOT);
        if(n.endsWith(".doc")||n.endsWith(".xls"))return "legacy";
        if(n.endsWith(".pdf"))return "pdf";
        if(n.endsWith(".docx"))return "docx";
        if(n.endsWith(".xlsx"))return "xlsx";
        if(n.matches(".*\\.(png|jpe?g|webp)$"))return "raster";
        if(n.matches(".*\\.(txt|md|markdown|log|csv|ini|json)$"))return "text";
        return "";
    }
    private static String byMime(String value){
        if(value==null)return "";
        String m=value.split(";",2)[0].trim().toLowerCase(Locale.ROOT);
        return switch(m){
            case "application/msword","application/vnd.ms-excel" -> "legacy";
            case "application/pdf","application/x-pdf" -> "pdf";
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx";
            case "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xlsx";
            case "image/png","image/jpeg","image/webp" -> "raster";
            case "text/plain","text/markdown","text/x-markdown","text/csv","application/csv","application/json","text/x-log","text/x-ini" -> "text";
            default -> "";
        };
    }
}
