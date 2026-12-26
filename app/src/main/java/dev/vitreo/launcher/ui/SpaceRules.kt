package dev.vitreo.launcher.ui

import java.security.MessageDigest
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal object SpaceRules {
    fun valid(mode:String, value:String) = when(mode) {
        "Pattern" -> value.length in 4..9 && value.all { it in '0'..'8' } && value.toSet().size==value.length
        "PIN" -> value.length in 6..16 && value.all { it in '0'..'9' }
        "Password" -> value.length in 8..128 && value.isNotBlank()
        else -> false
    }
    fun add(path:String, index:Int):String {
        if(index !in 0..8 || index.digitToChar() in path) return path
        val last=path.lastOrNull()?.digitToInt() ?: return index.toString()
        val center=if((last/3+index/3)%2==0 && (last%3+index%3)%2==0) (last+index)/2 else -1
        val skip = center>=0 && center.digitToChar() !in path
        return path+(if(skip) center.toString() else "")+index
    }
    fun delayMs(fails:Int)=if(fails<5) 0L else 30000L
    fun derive(value:String, salt:ByteArray):ByteArray {
        val spec=PBEKeySpec(value.toCharArray(),salt,600000,256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
               finally { spec.clearPassword() }
    }
    fun matches(value:String,salt:ByteArray,hash:ByteArray)=MessageDigest.isEqual(derive(value,salt),hash)
}
