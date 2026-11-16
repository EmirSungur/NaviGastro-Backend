package com.navigastro.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.navigastro.backend.dto.PublicMenuResponse;
import com.navigastro.backend.service.MenuService;
import com.navigastro.backend.service.MenuSnapshotLoader;
import com.navigastro.backend.service.MenuSnapshotLoader.Snapshot;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Menü önbelleği: veritabanı okuması azalır, ama jeton ve durum kuralları bozulmaz. */
class MenuServiceCacheTests {

    private static Snapshot active(String token) {
        return new Snapshot(true, token, PublicMenuResponse.failure("x"));
    }

    @Test
    void sureIcindeAyniRestoranVeritabaninaTekSeferGider() {
        MenuSnapshotLoader loader = mock(MenuSnapshotLoader.class);
        when(loader.load("a")).thenReturn(Optional.of(active("tok")));
        MenuService service = new MenuService(loader, 60);

        for (int i = 0; i < 5; i++) {
            service.getPublicMenu("a", "tok");
        }
        verify(loader, times(1)).load("a");
    }

    @Test
    void jetonOnbellekteyseBileHerIstekteDogrulanir() {
        MenuSnapshotLoader loader = mock(MenuSnapshotLoader.class);
        when(loader.load("a")).thenReturn(Optional.of(active("tok")));
        MenuService service = new MenuService(loader, 60);

        assertThat(service.getPublicMenu("a", "tok").reason()).isEqualTo("x");
        assertThat(service.getPublicMenu("a", "yanlis").reason()).isEqualTo("invalid_token");
        assertThat(service.getPublicMenu("a", null).reason()).isEqualTo("invalid_token");
    }

    @Test
    void olmayanRestoranOnbellegeAlinmazVePasifRestoranBildirilir() {
        MenuSnapshotLoader loader = mock(MenuSnapshotLoader.class);
        when(loader.load(anyString())).thenReturn(Optional.empty());
        when(loader.load("pasif")).thenReturn(Optional.of(new Snapshot(false, null, null)));
        MenuService service = new MenuService(loader, 60);

        assertThat(service.getPublicMenu("yok", "t").reason()).isEqualTo("not_found");
        service.getPublicMenu("yok", "t");
        verify(loader, times(2)).load("yok");
        assertThat(service.getPublicMenu("pasif", "t").reason()).isEqualTo("inactive");
    }

    @Test
    void sureDolunca_degisiklikYansir() throws Exception {
        MenuSnapshotLoader loader = mock(MenuSnapshotLoader.class);
        when(loader.load("a")).thenReturn(Optional.of(active("eski")));
        MenuService service = new MenuService(loader, 1);

        assertThat(service.getPublicMenu("a", "yeni").reason()).isEqualTo("invalid_token");
        when(loader.load("a")).thenReturn(Optional.of(active("yeni")));
        Thread.sleep(1200);
        assertThat(service.getPublicMenu("a", "yeni").reason()).isEqualTo("x");
    }

    @Test
    void onbellekKapaliyken_herIstekVeritabaninaGider() {
        MenuSnapshotLoader loader = mock(MenuSnapshotLoader.class);
        when(loader.load("a")).thenReturn(Optional.of(active("tok")));
        MenuService service = new MenuService(loader, 0);

        service.getPublicMenu("a", "tok");
        service.getPublicMenu("a", "tok");
        verify(loader, times(2)).load("a");
    }
}
