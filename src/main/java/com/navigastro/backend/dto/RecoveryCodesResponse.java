package com.navigastro.backend.dto;

import java.util.List;

/** Kurtarma kodları yalnızca bir kez gösterilir; sunucuda sadece özetleri saklanır. */
public record RecoveryCodesResponse(List<String> codes) {}
