package com.signa.app.domain.model.recognition

/** Ảnh đã xoay theo EXIF, giới hạn cạnh dài và nén JPEG; đúng bản gửi lên server nhận diện. */
class PreparedPhoto(val jpeg: ByteArray, val size: ImageSize)
