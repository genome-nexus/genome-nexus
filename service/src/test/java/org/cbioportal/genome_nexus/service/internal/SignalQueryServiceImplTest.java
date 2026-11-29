package org.cbioportal.genome_nexus.service.internal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.cbioportal.genome_nexus.component.annotation.NotationConverter;
import org.cbioportal.genome_nexus.component.annotation.ProteinChangeResolver;
import org.cbioportal.genome_nexus.component.search.SignalIndexBuilder;
import org.cbioportal.genome_nexus.component.search.SignalSearchEngine;
import org.cbioportal.genome_nexus.model.SignalMutation;
import org.cbioportal.genome_nexus.model.SignalQuery;
import org.cbioportal.genome_nexus.model.VariantAnnotation;
import org.cbioportal.genome_nexus.persistence.SignalMutationRepository;
import org.cbioportal.genome_nexus.persistence.VariantAnnotationRepository;
import org.junit.Test;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

public class SignalQueryServiceImplTest
{
    @Test
    public void indexesIncrementallyAndPreservesAllSearchResults()
    {
        SignalMutationRepository mutations = mock(SignalMutationRepository.class);
        VariantAnnotationRepository annotations = mock(VariantAnnotationRepository.class);
        ProteinChangeResolver proteins = mock(ProteinChangeResolver.class);
        when(proteins.resolveHgvspShort(any(VariantAnnotation.class))).thenReturn("p.G12D");
        SignalIndexBuilder builder = new SignalIndexBuilder(new NotationConverter(), proteins);
        AtomicInteger consumed = new AtomicInteger();
        AtomicBoolean closed = new AtomicBoolean();
        when(mutations.streamAllForIndex()).thenReturn(IntStream.rangeClosed(1, 2005)
            .mapToObj(i -> { consumed.incrementAndGet(); return mutation(i); })
            .onClose(() -> closed.set(true)));
        List<Integer> batchSizes = new ArrayList<>();
        when(annotations.findByVariantIn(anyList())).thenAnswer(invocation -> {
            List<String> variants = invocation.getArgument(0);
            // A database lookup must happen before reading the whole source.
            if (batchSizes.isEmpty()) {
                assertTrue(consumed.get() < 2005);
            }
            assertTrue(variants.size() <= 1000);
            batchSizes.add(variants.size());
            List<VariantAnnotation> result = new ArrayList<>();
            for (String variant : variants) {
                VariantAnnotation annotation = new VariantAnnotation();
                annotation.setVariantId(variant);
                result.add(annotation);
            }
            return result;
        });

        SignalQueryServiceImpl service = new SignalQueryServiceImpl(mutations, annotations,
            new SignalSearchEngine(), builder);
        List<SignalQuery> results = service.search("KRAS G12D", 3000);
        assertEquals(2005, results.size());
        assertEquals("7:g.1A>T", results.get(0).getVariant());
        assertEquals("7:g.2005A>T", results.get(2004).getVariant());
        assertEquals(2005, batchSizes.stream().mapToInt(Integer::intValue).sum());
        assertTrue(closed.get());
        verify(mutations, never()).findAll();
    }

    @Test
    public void emptyDatasetDoesNotQueryTheAnnotationCache()
    {
        SignalMutationRepository mutations = mock(SignalMutationRepository.class);
        VariantAnnotationRepository annotations = mock(VariantAnnotationRepository.class);
        when(mutations.streamAllForIndex()).thenReturn(Stream.empty());
        SignalQueryServiceImpl service = new SignalQueryServiceImpl(mutations, annotations,
            new SignalSearchEngine(), mock(SignalIndexBuilder.class));
        assertEquals(Collections.emptyList(), service.search("KRAS"));
        verifyZeroInteractions(annotations);
    }

    @Test
    public void closesTheMongoCursorWhenIndexingFails()
    {
        SignalMutationRepository mutations = mock(SignalMutationRepository.class);
        SignalIndexBuilder builder = mock(SignalIndexBuilder.class);
        AtomicBoolean closed = new AtomicBoolean();
        when(mutations.streamAllForIndex()).thenReturn(Stream.of(mutation(1)).onClose(() -> closed.set(true)));
        when(builder.findUniqueVariants(anyList())).thenThrow(new IllegalStateException("index failed"));
        try {
            new SignalQueryServiceImpl(mutations, mock(VariantAnnotationRepository.class), new SignalSearchEngine(), builder);
            fail("Index construction should report the failure");
        } catch (IllegalStateException ex) {
            assertEquals("index failed", ex.getMessage());
        }
        assertTrue(closed.get());
    }

    private SignalMutation mutation(int position)
    {
        SignalMutation mutation = new SignalMutation();
        mutation.setHugoGeneSymbol("KRAS");
        mutation.setChromosome("7");
        mutation.setStartPosition((long) position);
        mutation.setEndPosition((long) position);
        mutation.setReferenceAllele("A");
        mutation.setVariantAllele("T");
        return mutation;
    }
}
