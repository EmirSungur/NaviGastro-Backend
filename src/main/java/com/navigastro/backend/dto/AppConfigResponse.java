package com.navigastro.backend.dto;

/** İstemcinin, sunucunun uyguladığı sınırları önceden bilmesi için; kural kopyalamayı önler. */
public record AppConfigResponse(long maxImageBytes, int passwordMinLength) {}
