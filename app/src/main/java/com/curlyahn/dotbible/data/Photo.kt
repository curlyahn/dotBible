package com.curlyahn.dotbible.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File
import kotlin.math.max

/**
 * 설정 맨 위 헌정 문구 앞의 사진.
 * 앱에 들어 있지 않고, 휴대폰에서 직접 고른 사진만 이 휴대폰 안(앱 전용 공간)에 저장합니다.
 * 그래서 사진을 넣은 휴대폰(어머니 폰)에서만 보입니다.
 */
class Photo(context: Context) {
    private val file = File(context.filesDir, "dedication.jpg")

    fun load(): Bitmap? = if (file.exists()) BitmapFactory.decodeFile(file.path) else null

    /** 고른 사진을 600px 정도로 줄여 저장 */
    fun save(context: Context, uri: Uri) {
        val bmp: Bitmap = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
                val s = info.size
                val scale = 600f / max(s.width, s.height)
                if (scale < 1f) d.setTargetSize((s.width * scale).toInt(), (s.height * scale).toInt())
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            while (max(opts.outWidth, opts.outHeight) / (sample * 2) >= 600) sample *= 2
            context.contentResolver.openInputStream(uri)!!.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })!!
            }
        }
        val tmp = File(file.path + ".tmp")
        tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        tmp.renameTo(file)
    }

    fun delete() { file.delete() }
}
