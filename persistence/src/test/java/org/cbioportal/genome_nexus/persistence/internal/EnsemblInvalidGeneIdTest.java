package org.cbioportal.genome_nexus.persistence.internal;

import java.util.Collections;
import org.cbioportal.genome_nexus.model.EnsemblCanonical;
import org.junit.Test;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.*;

public class EnsemblInvalidGeneIdTest
{
    @Test
    public void malformedAndOverflowingIdsAreNotFoundWithoutQueryingMongo()
    {
        MongoTemplate mongo = mock(MongoTemplate.class);
        when(mongo.findAll(EnsemblCanonical.class, EnsemblRepositoryImpl.CANONICAL_TRANSCRIPTS_COLLECTION))
            .thenReturn(Collections.emptyList());
        EnsemblRepositoryImpl repository = new EnsemblRepositoryImpl(mongo);
        clearInvocations(mongo);

        for (String id : new String[]{"invalid_id", "99999999999999999999", "", null}) {
            assertNull(repository.getCanonicalEnsemblGeneIdByEntrezGeneId(id));
        }
        verifyZeroInteractions(mongo);
    }
}
