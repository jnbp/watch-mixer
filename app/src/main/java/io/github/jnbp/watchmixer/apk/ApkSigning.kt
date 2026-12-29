package io.github.jnbp.watchmixer.apk

import com.android.apksig.ApkSigner
import java.io.File

/** Signs a watch face package with signature schemes 2 and 3, all that Android 13 and later need. */
object ApkSigning {
    const val MIN_SDK = 36

    fun sign(input: File, output: File, signer: ApkSigner.SignerConfig) {
        ApkSigner.Builder(listOf(signer))
            .setInputApk(input)
            .setOutputApk(output)
            .setMinSdkVersion(MIN_SDK)
            .setV1SigningEnabled(false)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .build()
            .sign()
    }
}
