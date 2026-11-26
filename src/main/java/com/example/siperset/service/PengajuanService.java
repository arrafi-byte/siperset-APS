package com.example.siperset.service;

import com.example.siperset.model.*;
import com.example.siperset.repository.*;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class PengajuanService {

    @Autowired private AsetRepository asetRepository;
    @Autowired private JadwalAsetRepository jadwalAsetRepository;
    @Autowired private PengajuanRepository pengajuanRepository;
    @Autowired private DokumenRepository dokumenRepository;
    @Autowired private PersetujuanRepository persetujuanRepository;

    public record FormDetailInput(
            String sesiPenggunaan,
            String kategoriPemohon,
            String namaPenanggungJawab,
            String organisasi,
            String nomorInduk,
            String nomorWhatsApp,
            String email,
            String estimasiPeserta,
            String namaKegiatan,
            String deskripsiKegiatan
    ) {}

    // Seeder Data Awal
    @PostConstruct
    public void initDataAwal() {
        asetRepository.save(new Aset("AST-01", "Gedung Samantha Krida (SAMKRI)", 4500, 25000000.0));
        asetRepository.save(new Aset("AST-02", "Auditorium Widyaloka", 600, 8500000.0));
        asetRepository.save(new Aset("AST-03", "GOR Pertamina UB", 2000, 12000000.0));
        asetRepository.save(new Aset("AST-04", "Gedung Kreativitas Mahasiswa (GKM)", 400, 5000000.0));
        asetRepository.save(new Aset("AST-05", "Lapangan Rektorat", 3000, 7500000.0));
        asetRepository.save(new Aset("AST-06", "Gazebo Raden Wijaya", 100, 750000.0));

        // Satu pengajuan lama dummy
        Pengajuan dummyLama = new Pengajuan();
        dummyLama.setIdPengajuan("PGJ-LAMA");
        dummyLama.setIdAset("AST-01");
        dummyLama.setTanggalMulaiSewa(LocalDate.of(2026, 12, 10));
        dummyLama.setTanggalSelesaiSewa(LocalDate.of(2026, 12, 12));
        dummyLama.setStatusPengajuan("Disetujui");
        dummyLama.setTotalBiaya(75000000.0);
        pengajuanRepository.save(dummyLama);

        // Satu jadwal yang sudah "Dipesan" untuk menguji Alur Gagal A1 (Jadwal Bentrok)
        jadwalAsetRepository.save(new JadwalAset(
                "JDW-001", "AST-01", "PGJ-LAMA",
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12), "Dipesan"
        ));

        // Dokumen & antrean persetujuan dummy untuk konsistensi 5 entitas pada PGJ-LAMA
        dokumenRepository.save(new Dokumen("DOK-LAMA-1", "PGJ-LAMA", "/uploads/proposal_lama.pdf", "Valid"));
        dokumenRepository.save(new Dokumen("DOK-LAMA-2", "PGJ-LAMA", "/uploads/surat_lama.pdf", "Valid"));
        persetujuanRepository.save(new Persetujuan("APR-LAMA-1", "PGJ-LAMA", "Humas", "Disetujui"));
        persetujuanRepository.save(new Persetujuan("APR-LAMA-2", "PGJ-LAMA", "Wakil Dekan", "Disetujui"));
        persetujuanRepository.save(new Persetujuan("APR-LAMA-3", "PGJ-LAMA", "Kepala DTUK", "Disetujui"));
    }

    public List<Aset> getAllAset() {
        return asetRepository.findAll();
    }

    public List<Pengajuan> getAllPengajuan() {
        return pengajuanRepository.findAll();
    }

    public List<JadwalAset> getAllJadwal() {
        return jadwalAsetRepository.findAll();
    }

    public List<Dokumen> getAllDokumen() {
        return dokumenRepository.findAll();
    }

    public List<Persetujuan> getAllPersetujuan() {
        return persetujuanRepository.findAll();
    }

    public Pengajuan getPengajuanById(String idPengajuan) {
        return pengajuanRepository.findById(idPengajuan).orElse(null);
    }

    public Aset getAsetById(String idAset) {
        return asetRepository.findById(idAset).orElse(null);
    }

    public List<Persetujuan> getPersetujuanByPengajuan(String idPengajuan) {
        return persetujuanRepository.findAll().stream()
                .filter(p -> idPengajuan.equals(p.getIdPengajuan()))
                .toList();
    }

    public boolean cekKetersediaan(String idAset, LocalDate mulai, LocalDate selesai) {
        return jadwalAsetRepository.findJadwalBentrok(idAset, mulai, selesai).isEmpty();
    }

    public Double hitungTotalBiaya(Double tarifSewa, LocalDate mulai, LocalDate selesai) {
        return hitungTotalBiaya(tarifSewa, mulai, selesai, null);
    }

    public Double hitungTotalBiaya(Double tarifSewa, LocalDate mulai, LocalDate selesai, String kategori) {
        long durasiHari = ChronoUnit.DAYS.between(mulai, selesai) + 1;
        double total = durasiHari * tarifSewa;
        if ("civitas".equalsIgnoreCase(kategori)) {
            total = total * 0.70; // Subsidi 30% untuk internal civitas
        }
        return total;
    }

    @Transactional
    public Pengajuan submitPengajuan(Pengajuan pengajuan, MultipartFile berkasPdf) {
        return submitPengajuan(pengajuan, berkasPdf, null);
    }

    @Transactional
    public Pengajuan submitPengajuan(Pengajuan pengajuan, MultipartFile berkasPdf, String kategoriPemohon) {
        validateBasicPengajuan(pengajuan);
        String namaFile = validatePdfFile(berkasPdf, "Proposal Kegiatan Resmi");

        if (!cekKetersediaan(pengajuan.getIdAset(), pengajuan.getTanggalMulaiSewa(), pengajuan.getTanggalSelesaiSewa())) {
            throw new IllegalStateException("Jadwal aset pada tanggal tersebut sudah terisi (Dipesan). Silakan pilih tanggal lain.");
        }

        return simpanTransaksiPengajuan(pengajuan, kategoriPemohon, List.of(namaFile));
    }

    @Transactional
    public Pengajuan submitPengajuan(Pengajuan pengajuan,
                                     MultipartFile berkasProposal,
                                     MultipartFile berkasSurat,
                                     FormDetailInput detail) {
        validateBasicPengajuan(pengajuan);
        validateFormDetail(detail);

        String namaProposal = validatePdfFile(berkasProposal, "Proposal Kegiatan Resmi");
        String namaSurat = validatePdfFile(berkasSurat, "Surat Pengantar Dekanat / Identitas Pemohon");

        if (!cekKetersediaan(pengajuan.getIdAset(), pengajuan.getTanggalMulaiSewa(), pengajuan.getTanggalSelesaiSewa())) {
            throw new IllegalStateException("Jadwal aset pada tanggal tersebut sudah terisi (Dipesan). Silakan pilih tanggal lain.");
        }

        return simpanTransaksiPengajuan(pengajuan, detail.kategoriPemohon(), List.of(namaProposal, namaSurat));
    }

    @Transactional
    public Pengajuan submitPengajuanApi(Pengajuan pengajuan, String kategoriPemohon) {
        validateBasicPengajuan(pengajuan);

        if (!cekKetersediaan(pengajuan.getIdAset(), pengajuan.getTanggalMulaiSewa(), pengajuan.getTanggalSelesaiSewa())) {
            throw new IllegalStateException("Jadwal aset pada tanggal tersebut sudah terisi (Dipesan). Silakan pilih tanggal lain.");
        }

        return simpanTransaksiPengajuan(pengajuan, kategoriPemohon, List.of("api-dummy.pdf"));
    }

    private void validateBasicPengajuan(Pengajuan pengajuan) {
        if (pengajuan == null) {
            throw new IllegalArgumentException("Data formulir pengajuan tidak boleh kosong.");
        }
        if (pengajuan.getIdAset() == null || pengajuan.getIdAset().trim().isEmpty()) {
            throw new IllegalArgumentException("Fasilitas aset wajib dipilih.");
        }
        if (pengajuan.getTanggalMulaiSewa() == null || pengajuan.getTanggalSelesaiSewa() == null) {
            throw new IllegalArgumentException("Tanggal mulai sewa dan tanggal selesai sewa wajib diisi.");
        }
        if (pengajuan.getTanggalSelesaiSewa().isBefore(pengajuan.getTanggalMulaiSewa())) {
            throw new IllegalArgumentException("Tanggal selesai sewa tidak boleh mendahului tanggal mulai sewa.");
        }
    }

    private void validateFormDetail(FormDetailInput detail) {
        if (detail == null
                || isBlank(detail.sesiPenggunaan())
                || isBlank(detail.kategoriPemohon())
                || isBlank(detail.namaPenanggungJawab())
                || isBlank(detail.organisasi())
                || isBlank(detail.nomorInduk())
                || isBlank(detail.nomorWhatsApp())
                || isBlank(detail.email())
                || isBlank(detail.estimasiPeserta())
                || isBlank(detail.namaKegiatan())
                || isBlank(detail.deskripsiKegiatan())) {
            throw new IllegalArgumentException("Seluruh kolom isian formulir (Langkah 1 dan Langkah 2) wajib dilengkapi.");
        }
        try {
            int peserta = Integer.parseInt(detail.estimasiPeserta().trim());
            if (peserta <= 0) {
                throw new IllegalArgumentException("Estimasi kehadiran peserta harus lebih dari 0.");
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Estimasi kehadiran peserta harus berupa angka yang valid.");
        }
    }

    private String validatePdfFile(MultipartFile berkasPdf, String label) {
        if (berkasPdf == null || berkasPdf.isEmpty()) {
            throw new IllegalArgumentException("Berkas " + label + " (PDF) wajib diunggah.");
        }
        String namaFile = berkasPdf.getOriginalFilename();
        if (namaFile == null || !namaFile.toLowerCase().endsWith(".pdf")) {
            throw new IllegalArgumentException("Berkas " + label + " wajib berformat PDF.");
        }
        if (berkasPdf.getSize() > 10 * 1024 * 1024) {
            throw new IllegalArgumentException("Ukuran berkas " + label + " melebihi batas maksimal 10 MB.");
        }
        return namaFile;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private Pengajuan simpanTransaksiPengajuan(Pengajuan pengajuan, String kategoriPemohon, List<String> namaBerkasList) {
        Aset aset = asetRepository.findById(pengajuan.getIdAset())
                .orElseThrow(() -> new NoSuchElementException("Aset tidak ditemukan."));

        String suffix = UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        String idBaru = "PGJ-" + suffix;
        pengajuan.setIdPengajuan(idBaru);
        pengajuan.setStatusPengajuan("Diajukan");
        pengajuan.setTotalBiaya(hitungTotalBiaya(
                aset.getTarifSewa(),
                pengajuan.getTanggalMulaiSewa(),
                pengajuan.getTanggalSelesaiSewa(),
                kategoriPemohon));
        pengajuanRepository.save(pengajuan);

        for (int i = 0; i < namaBerkasList.size(); i++) {
            Dokumen dok = new Dokumen(
                    "DOK-" + suffix + "-" + (i + 1),
                    idBaru,
                    "/uploads/" + namaBerkasList.get(i),
                    "Menunggu");
            dokumenRepository.save(dok);
        }

        JadwalAset jadwal = new JadwalAset(
                "JDW-" + suffix,
                aset.getIdAset(),
                idBaru,
                pengajuan.getTanggalMulaiSewa(),
                pengajuan.getTanggalSelesaiSewa(),
                "Dipesan");
        jadwalAsetRepository.save(jadwal);

        List<String> levels = List.of("Humas", "Wakil Dekan", "Kepala DTUK");
        for (int i = 0; i < levels.size(); i++) {
            Persetujuan persetujuan = new Persetujuan(
                    "APR-" + suffix + "-" + (i + 1),
                    idBaru,
                    levels.get(i),
                    "Menunggu");
            persetujuanRepository.save(persetujuan);
        }

        return pengajuan;
    }
}