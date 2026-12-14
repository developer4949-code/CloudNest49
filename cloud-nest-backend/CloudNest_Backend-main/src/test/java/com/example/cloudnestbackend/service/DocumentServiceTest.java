package com.example.cloudnestbackend.service;

import com.example.cloudnestbackend.entity.Document;
import com.example.cloudnestbackend.entity.DocumentAccess;
import com.example.cloudnestbackend.entity.DocumentVersion;
import com.example.cloudnestbackend.entity.User;
import com.example.cloudnestbackend.repository.DocumentAccessRepository;
import com.example.cloudnestbackend.repository.DocumentRepository;
import com.example.cloudnestbackend.repository.DocumentVersionRepository;
import com.example.cloudnestbackend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    private static final String OWNER = "owner@cloudnest.test";
    private static final String REVIEWER = "reviewer@cloudnest.test";

    @Mock private DocumentRepository documentRepository;
    @Mock private DocumentVersionRepository versionRepository;
    @Mock private DocumentAccessRepository accessRepository;
    @Mock private UserRepository userRepository;
    @Mock private S3Service s3Service;

    @InjectMocks private DocumentService documentService;

    private User owner;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setEmail(OWNER);
        owner.setFullName("CloudNest Owner");
    }

    @Test
    void uploadDocumentStoresFileAndPersistsInitialMetadataAndVersion() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "report.pdf", "application/pdf", "sample-pdf".getBytes());

        when(userRepository.findByEmail(OWNER)).thenReturn(Optional.of(owner));
        when(documentRepository.findByOwnerEmailAndName(OWNER, "report.pdf"))
                .thenReturn(Optional.empty());
        when(documentRepository.save(any(Document.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Document saved = documentService.uploadDocument(file, OWNER);

        assertNotNull(saved.getId());
        assertEquals("report.pdf", saved.getName());
        assertEquals(OWNER, saved.getOwnerEmail());
        assertEquals(1, saved.getCurrentVersion());
        assertEquals(file.getSize(), saved.getSize());
        assertEquals(owner, saved.getOwner());

        verify(s3Service).uploadFile(
                argThat(key -> key.startsWith("documents/" + saved.getId() + "/v1-")),
                same(file));

        ArgumentCaptor<DocumentVersion> versionCaptor =
                ArgumentCaptor.forClass(DocumentVersion.class);
        verify(versionRepository).save(versionCaptor.capture());
        assertEquals(saved, versionCaptor.getValue().getDocument());
        assertEquals(1, versionCaptor.getValue().getVersionNumber());
        assertEquals(file.getSize(), versionCaptor.getValue().getSize());
    }

    @Test
    void uploadDocumentFailsWhenOwnerDoesNotExist() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "report.pdf", "application/pdf", new byte[] {1});
        when(userRepository.findByEmail(OWNER)).thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> documentService.uploadDocument(file, OWNER));

        assertTrue(exception.getMessage().contains("User not found"));
        verifyNoInteractions(s3Service);
        verify(documentRepository, never()).save(any(Document.class));
    }

    @Test
    void uploadNewVersionUpdatesDocumentAndCreatesVersionHistory() throws Exception {
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId);
        document.setName("report.pdf");
        document.setOwnerEmail(OWNER);
        document.setCurrentVersion(1);
        document.setS3Key("documents/" + documentId + "/v1-report.pdf");

        MockMultipartFile file = new MockMultipartFile(
                "file", "report-v2.pdf", "application/pdf", "updated-content".getBytes());

        when(documentRepository.findById(documentId)).thenReturn(Optional.of(document));

        documentService.uploadNewVersion(documentId, file, OWNER);

        assertEquals(2, document.getCurrentVersion());
        assertEquals(file.getSize(), document.getSize());
        assertTrue(document.getS3Key().contains("/v2-report-v2.pdf"));

        verify(s3Service).uploadFile(document.getS3Key(), file);
        verify(versionRepository).save(argThat(version ->
                version.getDocument().equals(document)
                        && version.getVersionNumber() == 2
                        && version.getSize() == file.getSize()));
        verify(documentRepository).save(document);
    }

    @Test
    void uploadNewVersionRejectsAUserWhoDoesNotOwnTheDocument() {
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId);
        document.setOwnerEmail(OWNER);

        when(documentRepository.findById(documentId)).thenReturn(Optional.of(document));

        MockMultipartFile file = new MockMultipartFile(
                "file", "report.pdf", "application/pdf", new byte[] {1});

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> documentService.uploadNewVersion(documentId, file, REVIEWER));

        assertEquals("Only the owner can upload new versions", exception.getMessage());
        verifyNoInteractions(s3Service);
        verify(versionRepository, never()).save(any(DocumentVersion.class));
    }

    @Test
    void grantAccessPersistsAccessForDocumentOwner() {
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId);
        document.setOwnerEmail(OWNER);
        Instant expiry = Instant.parse("2030-01-01T00:00:00Z");

        when(documentRepository.findById(documentId)).thenReturn(Optional.of(document));

        String token = documentService.grantAccess(documentId, REVIEWER, OWNER, expiry);

        assertNotNull(token);
        assertFalse(token.isBlank());

        ArgumentCaptor<DocumentAccess> accessCaptor =
                ArgumentCaptor.forClass(DocumentAccess.class);
        verify(accessRepository).save(accessCaptor.capture());
        assertEquals(document, accessCaptor.getValue().getDocument());
        assertEquals(REVIEWER, accessCaptor.getValue().getUserEmail());
        assertEquals(token, accessCaptor.getValue().getAccessToken());
        assertEquals(expiry, accessCaptor.getValue().getExpiresAt());
        assertFalse(accessCaptor.getValue().isRevoked());
    }

    @Test
    void grantAccessRejectsNonOwner() {
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId);
        document.setOwnerEmail(OWNER);
        when(documentRepository.findById(documentId)).thenReturn(Optional.of(document));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> documentService.grantAccess(documentId, REVIEWER, REVIEWER, null));

        assertEquals("Only the owner can grant access", exception.getMessage());
        verify(accessRepository, never()).save(any(DocumentAccess.class));
    }

    @Test
    void ownerCanGenerateDownloadUrl() {
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId);
        document.setOwnerEmail(OWNER);
        document.setS3Key("documents/" + documentId + "/v1-report.pdf");

        when(documentRepository.findById(documentId)).thenReturn(Optional.of(document));
        when(accessRepository.findByDocumentId(documentId)).thenReturn(java.util.List.of());
        when(s3Service.generatePresignedDownloadUrl(document.getS3Key()))
                .thenReturn("https://s3.test/download");

        String url = documentService.getDownloadUrl(documentId, OWNER);

        assertEquals("https://s3.test/download", url);
        verify(s3Service).generatePresignedDownloadUrl(document.getS3Key());
    }

    @Test
    void downloadIsDeniedWhenRequesterIsNeitherOwnerNorActiveReviewer() {
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId);
        document.setOwnerEmail(OWNER);
        document.setS3Key("documents/private.pdf");

        when(documentRepository.findById(documentId)).thenReturn(Optional.of(document));
        when(accessRepository.findByDocumentId(documentId)).thenReturn(java.util.List.of());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> documentService.getDownloadUrl(documentId, REVIEWER));

        assertEquals("Not authorized to access this document", exception.getMessage());
        verify(s3Service, never()).generatePresignedDownloadUrl(anyString());
    }

    @Test
    void activeReviewerCanGenerateDownloadUrl() {
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId);
        document.setOwnerEmail(OWNER);
        document.setS3Key("documents/shared.pdf");

        DocumentAccess access = new DocumentAccess(
                document, REVIEWER, "review-token", Instant.now().plusSeconds(3600));

        when(documentRepository.findById(documentId)).thenReturn(Optional.of(document));
        when(accessRepository.findByDocumentId(documentId))
                .thenReturn(java.util.List.of(access));
        when(s3Service.generatePresignedDownloadUrl(document.getS3Key()))
                .thenReturn("https://s3.test/shared-download");

        assertEquals(
                "https://s3.test/shared-download",
                documentService.getDownloadUrl(documentId, REVIEWER));
    }

    @Test
    void onlyDocumentOwnerCanRevokeAccessById() {
        UUID accessId = UUID.randomUUID();
        Document document = new Document();
        document.setOwnerEmail(OWNER);
        DocumentAccess access = new DocumentAccess(
                document, REVIEWER, "review-token", Instant.now().plusSeconds(3600));

        when(accessRepository.findById(accessId)).thenReturn(Optional.of(access));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> documentService.revokeAccessById(accessId, REVIEWER));

        assertEquals("Not authorized to revoke this access", exception.getMessage());
        assertFalse(access.isRevoked());
        verify(accessRepository, never()).save(access);
    }
}
