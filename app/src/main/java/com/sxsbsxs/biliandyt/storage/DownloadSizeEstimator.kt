package com.sxsbsxs.biliandyt.storage
object DownloadSizeEstimator {
 fun fromBitrateKbps(kbps:Long,duration:Long):Long?{if(kbps<=0||duration<=0)return null;return(kbps.toDouble()*1000/8*duration).toLong().coerceAtLeast(1)}
 fun formatBytes(bytes:Long):String{require(bytes>=0);if(bytes<1024)return "$bytes B";val units=listOf("KB","MB","GB","TB");var n=bytes.toDouble();var i=-1;do{n/=1024;i++}while(n>=1024&&i<units.lastIndex);return String.format(java.util.Locale.ROOT,"%.1f %s",n,units[i])}
}