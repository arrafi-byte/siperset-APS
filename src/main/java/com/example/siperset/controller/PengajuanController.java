package com.example.siperset.controller;

import com.example.siperset.model.Aset;
import com.example.siperset.model.Pengajuan;
import com.example.siperset.model.Persetujuan;
import com.example.siperset.service.PengajuanService;
import com.example.siperset.service.PengajuanService.FormDetailInput;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@Controller
@RequestMapping("/pengajuan")
public class PengajuanController {

    @Autowired
    private PengajuanService pengajuanService;

    @GetMapping
    public String index(@RequestParam(value = "id", required = false) String idCari, Model model) {
        List<Aset> daftarAset = pengajuanService.getAllAset();
        List<Pengajuan> daftarPengajuan = pengajuanService.getAllPengajuan();

        model.addAttribute("daftarAset", daftarAset);
        model.addAttribute("daftarPengajuan", daftarPengajuan);
        model.addAttribute("daftarJadwal", pengajuanService.getAllJadwal());
        model.addAttribute("daftarDokumen", pengajuanService.getAllDokumen());
        model.addAttribute("daftarPersetujuan", pengajuanService.getAllPersetujuan());

        Pengajuan terpilih = null;
        if (idCari != null && !idCari.trim().isEmpty()) {
            String idTrim = idCari.trim();
            terpilih = pengajuanService.getPengajuanById(idTrim);
            model.addAttribute("idPencarian", idTrim);
            if (terpilih == null) {
                model.addAttribute("pesanCariError", "Nomor registrasi \"" + idTrim + "\" tidak ditemukan.");
            }
        } else if (!daftarPengajuan.isEmpty()) {
            terpilih = daftarPengajuan.get(daftarPengajuan.size() - 1);
            model.addAttribute("idPencarian", terpilih.getIdPengajuan());
        } else {
            model.addAttribute("idPencarian", "");
        }

        if (terpilih != null) {
            Aset asetTerpilih = pengajuanService.getAsetById(terpilih.getIdAset());
            List<Persetujuan> persetujuanTerpilih = pengajuanService.getPersetujuanByPengajuan(terpilih.getIdPengajuan());
            long durasiHari = ChronoUnit.DAYS.between(terpilih.getTanggalMulaiSewa(), terpilih.getTanggalSelesaiSewa()) + 1;

            model.addAttribute("pengajuanTerpilih", terpilih);
            model.addAttribute("asetTerpilih", asetTerpilih);
            model.addAttribute("persetujuanTerpilih", persetujuanTerpilih);
            model.addAttribute("durasiHari", durasiHari);
        }

        return "pengajuan/hasil";
    }

    @GetMapping("/tambah")
    public String tampilkanFormPengajuan(Model model) {
        if (!model.containsAttribute("pengajuan")) {
            model.addAttribute("pengajuan", new Pengajuan());
        }
        if (!model.containsAttribute("formDetail")) {
            model.addAttribute("formDetail", new HashMap<String, String>());
        }
        model.addAttribute("daftarAset", pengajuanService.getAllAset());
        return "pengajuan/form-pengajuan";
    }

    @PostMapping("/simpan")
    public String kirimPengajuan(@Valid @ModelAttribute("pengajuan") Pengajuan pengajuan,
                                 BindingResult result,
                                 @RequestParam(value = "berkas", required = false) MultipartFile berkas,
                                 @RequestParam(value = "berkasSurat", required = false) MultipartFile berkasSurat,
                                 @RequestParam(value = "sesiPenggunaan", required = false) String sesiPenggunaan,
                                 @RequestParam(value = "kategoriPemohon", required = false) String kategoriPemohon,
                                 @RequestParam(value = "namaPenanggungJawab", required = false) String namaPenanggungJawab,
                                 @RequestParam(value = "organisasi", required = false) String organisasi,
                                 @RequestParam(value = "nomorInduk", required = false) String nomorInduk,
                                 @RequestParam(value = "nomorWhatsApp", required = false) String nomorWhatsApp,
                                 @RequestParam(value = "email", required = false) String email,
                                 @RequestParam(value = "estimasiPeserta", required = false) String estimasiPeserta,
                                 @RequestParam(value = "namaKegiatan", required = false) String namaKegiatan,
                                 @RequestParam(value = "deskripsiKegiatan", required = false) String deskripsiKegiatan,
                                 Model model,
                                 RedirectAttributes redirectAttributes) {
        Map<String, String> formDetailMap = buildFormDetailMap(
                sesiPenggunaan, kategoriPemohon, namaPenanggungJawab, organisasi,
                nomorInduk, nomorWhatsApp, email, estimasiPeserta, namaKegiatan, deskripsiKegiatan
        );

        if (result.hasErrors()) {
            model.addAttribute("daftarAset", pengajuanService.getAllAset());
            model.addAttribute("formDetail", formDetailMap);
            String errorMsg = result.getAllErrors().stream()
                    .map(org.springframework.context.support.DefaultMessageSourceResolvable::getDefaultMessage)
                    .findFirst().orElse("Data formulir tidak lengkap atau tidak sesuai.");
            model.addAttribute("pesanError", errorMsg);
            return "pengajuan/form-pengajuan";
        }

        try {
            FormDetailInput detail = new FormDetailInput(
                    sesiPenggunaan, kategoriPemohon, namaPenanggungJawab, organisasi,
                    nomorInduk, nomorWhatsApp, email, estimasiPeserta, namaKegiatan, deskripsiKegiatan
            );
            Pengajuan tersimpan = pengajuanService.submitPengajuan(pengajuan, berkas, berkasSurat, detail);
            redirectAttributes.addFlashAttribute("pesanSukses",
                    "Pengajuan berhasil dikirim! Nomor Registrasi: " + tersimpan.getIdPengajuan()
                            + " | Total Biaya: Rp " + String.format("%,.0f", tersimpan.getTotalBiaya()));
            return "redirect:/pengajuan";
        } catch (IllegalArgumentException | IllegalStateException | NoSuchElementException e) {
            model.addAttribute("daftarAset", pengajuanService.getAllAset());
            model.addAttribute("formDetail", formDetailMap);
            model.addAttribute("pesanError", e.getMessage());
            return "pengajuan/form-pengajuan";
        }
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handleMaxSizeException(MaxUploadSizeExceededException exc,
                                         RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("pesanError", "Ukuran berkas dokumen melebihi batas maksimal 10 MB.");
        return "redirect:/pengajuan/tambah";
    }

    @GetMapping("/api/cek-jadwal")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> cekJadwalApi(@RequestParam("idAset") String idAset,
                                                            @RequestParam("tanggalMulai") String tanggalMulai,
                                                            @RequestParam("tanggalSelesai") String tanggalSelesai) {
        if (idAset == null || idAset.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "tersedia", false,
                    "pesan", "Pilih fasilitas atau gedung terlebih dahulu untuk mengecek jadwal."
            ));
        }
        LocalDate mulai;
        LocalDate selesai;
        try {
            mulai = LocalDate.parse(tanggalMulai);
            selesai = LocalDate.parse(tanggalSelesai);
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of(
                    "tersedia", false,
                    "pesan", "Format tanggal tidak valid."
            ));
        }

        if (selesai.isBefore(mulai)) {
            return ResponseEntity.ok(Map.of(
                    "tersedia", false,
                    "pesan", "Tanggal selesai peminjaman tidak boleh mendahului tanggal mulai sewa."
            ));
        }

        long durasiHari = ChronoUnit.DAYS.between(mulai, selesai) + 1;
        boolean tersedia = pengajuanService.cekKetersediaan(idAset, mulai, selesai);
        if (!tersedia) {
            return ResponseEntity.ok(Map.of(
                    "tersedia", false,
                    "durasiHari", durasiHari,
                    "pesan", "Jadwal aset pada tanggal tersebut sudah terisi (Dipesan). Silakan pilih tanggal lain."
            ));
        }

        return ResponseEntity.ok(Map.of(
                "tersedia", true,
                "durasiHari", durasiHari,
                "pesan", "Jadwal Bebas & Tersedia! Durasi peminjaman: " + durasiHari + " Hari. Anda dapat melanjutkan ke pengisian data identitas kegiatan."
        ));
    }

    // Endpoint tambahan untuk pengujian curl di Subbab 6.7
    @PostMapping("/api")
    @ResponseBody
    public ResponseEntity<Object> apiSubmit(@RequestBody Map<String, String> req) {
        try {
            String idAset = req.get("idAset");
            String tglMulaiStr = req.get("tanggalMulai");
            String tglSelesaiStr = req.get("tanggalSelesai");
            String kategori = req.get("kategoriPemohon");

            if (idAset == null || idAset.trim().isEmpty() || tglMulaiStr == null || tglSelesaiStr == null) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("status", "gagal", "pesan", "Data isian belum lengkap (idAset, tanggalMulai, dan tanggalSelesai wajib diisi)."));
            }

            LocalDate mulai;
            LocalDate selesai;
            try {
                mulai = LocalDate.parse(tglMulaiStr);
                selesai = LocalDate.parse(tglSelesaiStr);
            } catch (Exception ex) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("status", "gagal", "pesan", "Format tanggal tidak valid. Gunakan format YYYY-MM-DD."));
            }

            Pengajuan p = new Pengajuan();
            p.setIdAset(idAset);
            p.setTanggalMulaiSewa(mulai);
            p.setTanggalSelesaiSewa(selesai);

            Pengajuan tersimpan = pengajuanService.submitPengajuanApi(p, kategori);

            return ResponseEntity.ok(Map.of(
                    "status", "berhasil",
                    "idPengajuan", tersimpan.getIdPengajuan(),
                    "idAset", tersimpan.getIdAset(),
                    "statusJadwal", "Dipesan",
                    "totalBiaya", tersimpan.getTotalBiaya()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("status", "gagal", "pesan", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("status", "gagal", "pesan", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("status", "gagal", "pesan", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("status", "error", "pesan", e.getMessage()));
        }
    }

    private Map<String, String> buildFormDetailMap(String sesiPenggunaan,
                                                   String kategoriPemohon,
                                                   String namaPenanggungJawab,
                                                   String organisasi,
                                                   String nomorInduk,
                                                   String nomorWhatsApp,
                                                   String email,
                                                   String estimasiPeserta,
                                                   String namaKegiatan,
                                                   String deskripsiKegiatan) {
        Map<String, String> map = new HashMap<>();
        map.put("sesiPenggunaan", sesiPenggunaan != null ? sesiPenggunaan : "");
        map.put("kategoriPemohon", kategoriPemohon != null ? kategoriPemohon : "");
        map.put("namaPenanggungJawab", namaPenanggungJawab != null ? namaPenanggungJawab : "");
        map.put("organisasi", organisasi != null ? organisasi : "");
        map.put("nomorInduk", nomorInduk != null ? nomorInduk : "");
        map.put("nomorWhatsApp", nomorWhatsApp != null ? nomorWhatsApp : "");
        map.put("email", email != null ? email : "");
        map.put("estimasiPeserta", estimasiPeserta != null ? estimasiPeserta : "");
        map.put("namaKegiatan", namaKegiatan != null ? namaKegiatan : "");
        map.put("deskripsiKegiatan", deskripsiKegiatan != null ? deskripsiKegiatan : "");
        return map;
    }
}