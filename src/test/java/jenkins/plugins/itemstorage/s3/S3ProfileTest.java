package jenkins.plugins.itemstorage.s3;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.ListObjectsRequest;
import com.amazonaws.services.s3.model.ObjectListing;
import com.amazonaws.services.s3.model.S3ObjectSummary;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class S3ProfileTest {

    private static final String BUCKET = "bucket";

    private AmazonS3 client;
    private S3Profile profile;

    @BeforeEach
    void setUp() {
        client = mock(AmazonS3.class);
        ClientHelper helper = mock(ClientHelper.class);
        when(helper.client()).thenReturn(client);
        profile = new S3Profile(helper, "instances1/");
    }

    @Test
    void existsIsTrueForAnObject() {
        givenObjects("instances1/job/cache/abc.tgz");

        assertTrue(profile.exists(BUCKET, "job/cache/abc.tgz"));
    }

    /**
     * The cache "folder" that jobcacher removes when it grows beyond its maximum size is never an object itself;
     * only the objects below it are.
     */
    @Test
    void existsIsTrueForAPrefixWithObjectsBelowIt() {
        givenObjects("instances1/job/cache/abc.tgz");

        assertTrue(profile.exists(BUCKET, "job/cache"));
    }

    @Test
    void existsIsFalseWhenNothingIsStored() {
        givenObjects();

        assertFalse(profile.exists(BUCKET, "job/cache"));
    }

    @Test
    void existsIsFalseForAKeyThatOnlySharesItsStart() {
        givenObjects("instances1/job/cache/abc.tgz", "instances1/job/cache-old/abc.tgz");

        assertFalse(profile.exists(BUCKET, "job/cache/ab"));
        assertFalse(profile.exists(BUCKET, "job/cach"));
    }

    private void givenObjects(String... keys) {
        Set<String> stored = Set.of(keys);
        when(client.doesObjectExist(any(), any()))
                .thenAnswer(invocation -> stored.contains(invocation.<String>getArgument(1)));
        when(client.listObjects(argThat((ListObjectsRequest request) -> request != null)))
                .thenAnswer(invocation -> {
                    ListObjectsRequest request = invocation.getArgument(0);
                    ObjectListing listing = new ObjectListing();
                    stored.stream()
                            .filter(key -> key.startsWith(request.getPrefix()))
                            .sorted()
                            .limit(request.getMaxKeys() == null ? Long.MAX_VALUE : request.getMaxKeys())
                            .forEach(key -> {
                                S3ObjectSummary summary = new S3ObjectSummary();
                                summary.setBucketName(request.getBucketName());
                                summary.setKey(key);
                                listing.getObjectSummaries().add(summary);
                            });
                    return listing;
                });
    }
}
