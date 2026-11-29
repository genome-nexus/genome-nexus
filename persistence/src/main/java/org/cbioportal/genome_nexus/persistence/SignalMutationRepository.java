package org.cbioportal.genome_nexus.persistence;

import org.cbioportal.genome_nexus.model.SignalMutation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.stream.Stream;

public interface SignalMutationRepository extends MongoRepository<SignalMutation, String>
{
    @Query(value = "{}", fields = "{ '_id': 0, 'hugo_gene_symbol': 1, 'chromosome': 1, " +
        "'start_position': 1, 'end_position': 1, 'reference_allele': 1, 'variant_allele': 1 }")
    Stream<SignalMutation> streamAllForIndex();

    List<SignalMutation> findByHugoGeneSymbol(String hugoGeneSymbol);
    List<SignalMutation> findByHugoGeneSymbolIn(List<String> hugoGeneSymbol);
    List<SignalMutation> findByChromosomeAndStartPositionAndEndPositionAndReferenceAlleleAndVariantAllele(
        String chromosome,
        Long startPosition,
        Long endPosition,
        String referenceAllele,
        String variantAllele
    );
    List<SignalMutation> findByChromosomeAndStartPositionAndEndPositionAndVariantAllele(
        String chromosome,
        Long startPosition,
        Long endPosition,
        String variantAllele
    );
}
