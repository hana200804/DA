package com.signa.app.ui.navigation

/** Ứng dụng không có chế độ khách: chưa đăng nhập thì chỉ hiện luồng đăng nhập. */
internal enum class SignaAppUiState { Loading, SignedOut, Authenticated }
