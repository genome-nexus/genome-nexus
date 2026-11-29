package org.cbioportal.genome_nexus.web.error;

import javax.servlet.RequestDispatcher;

import org.cbioportal.genome_nexus.GenomeNexusAnnotation;
import org.cbioportal.genome_nexus.service.EnsemblService;
import org.cbioportal.genome_nexus.service.GeneXrefService;
import org.cbioportal.genome_nexus.service.exception.NoEnsemblGeneIdForEntrezGeneIdException;
import org.cbioportal.genome_nexus.service.exception.NoEnsemblGeneIdForHugoSymbolException;
import org.cbioportal.genome_nexus.web.EnsemblController;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class ApiErrorResponseTest
{
    private MockMvc mvc;
    private EnsemblService ensemblService;

    @Before
    public void setup()
    {
        ensemblService = mock(EnsemblService.class);
        mvc = MockMvcBuilders.standaloneSetup(new GenomeNexusAnnotation(),
            new EnsemblController(ensemblService, mock(GeneXrefService.class)))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    public void unknownApiPathKeeps404WithoutAcceptHeader() throws Exception
    {
        mvc.perform(get("/error")
            .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 404)
            .requestAttr(RequestDispatcher.ERROR_REQUEST_URI, "/ensembl/missing"))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    public void malformedPostKeeps400() throws Exception
    {
        mvc.perform(post("/error")
            .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 400)
            .requestAttr(RequestDispatcher.ERROR_REQUEST_URI, "/pfam/domain"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Bad Request"));
    }

    @Test
    public void frontendRoutesStillForwardToTheApplication() throws Exception
    {
        for (String path : new String[]{"/variant/7:g.140453136A>T", "/annotation", "/patient", "/news", "/api"}) {
            mvc.perform(get("/error")
                .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 404)
                .requestAttr(RequestDispatcher.ERROR_REQUEST_URI, path))
                .andExpect(status().isOk()).andExpect(forwardedUrl("/"));
        }
    }

    @Test
    public void annotationFormSharesItsPathWithThePostApi() throws Exception
    {
        mvc.perform(get("/error")
            .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 405)
            .requestAttr(RequestDispatcher.ERROR_REQUEST_URI, "/annotation"))
            .andExpect(status().isOk()).andExpect(forwardedUrl("/"));
    }

    @Test
    public void frontendFallbackWorksUnderAContextPath() throws Exception
    {
        mvc.perform(get("/gn/error").contextPath("/gn")
            .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 404)
            .requestAttr(RequestDispatcher.ERROR_REQUEST_URI, "/gn/variant/7:g.140453136A>T"))
            .andExpect(status().isOk()).andExpect(forwardedUrl("/"));
    }

    @Test
    public void frontendServerErrorsAreNotTurnedIntoSuccess() throws Exception
    {
        mvc.perform(get("/error")
            .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 500)
            .requestAttr(RequestDispatcher.ERROR_REQUEST_URI, "/variant/7:g.140453136A>T"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.status").value(500));
    }

    @Test
    public void missingCanonicalGenesReturnJson404() throws Exception
    {
        when(ensemblService.getCanonicalEnsemblGeneIdByEntrezGeneId("9999"))
            .thenThrow(new NoEnsemblGeneIdForEntrezGeneIdException("9999"));
        when(ensemblService.getCanonicalEnsemblGeneIdByHugoSymbol("MISSING"))
            .thenThrow(new NoEnsemblGeneIdForHugoSymbolException("MISSING"));
        mvc.perform(get("/ensembl/canonical-gene/entrez/9999"))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Entrez Gene Id not found: 9999"));
        mvc.perform(get("/ensembl/canonical-gene/hgnc/MISSING"))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Hugo Symbol not found: MISSING"));
    }
}
