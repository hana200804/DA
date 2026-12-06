package com.signa.app.domain.vision

import com.signa.app.domain.model.recognition.ImageBox
import com.signa.app.domain.model.recognition.ImageSize
import com.signa.app.domain.model.recognition.PreparedPhoto

/** Chuẩn bị ảnh người dùng chọn để nhận diện và cắt vùng biển để gửi đề xuất. */
interface PhotoProcessor {
    /** @throws com.signa.app.domain.model.recognition.PhotoTooLargeException khi ảnh vượt 10 MB. */
    suspend fun prepare(uri: String): PreparedPhoto

    /** Cắt [box] (theo tọa độ của [image]) từ [photo], trả JPEG không quá MAX_CROP_BYTES. */
    suspend fun crop(photo: PreparedPhoto, image: ImageSize, box: ImageBox): ByteArray
}
