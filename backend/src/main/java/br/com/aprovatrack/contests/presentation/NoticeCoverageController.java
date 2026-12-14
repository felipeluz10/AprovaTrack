package br.com.aprovatrack.contests.presentation;

import br.com.aprovatrack.contests.application.NoticeCoverageService;
import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class NoticeCoverageController {
    private final NoticeCoverageService service;
    public NoticeCoverageController(NoticeCoverageService service){this.service=service;}
    public record ItemResponse(UUID itemId,UUID parentItemId,String originalText,String itemType,boolean leaf,
        int confirmedMappings,int suggestedMappings,int rejectedMappings,int leafCount,int mappedLeafCount,
        BigDecimal totalWeight,BigDecimal coveredWeight,BigDecimal percentage){}
    public record CoverageResponse(UUID noticeVersionId,int totalLeafCount,int mappedLeafCount,BigDecimal totalWeight,
        BigDecimal coveredWeight,BigDecimal percentage,String weightingMethod,List<ItemResponse> items){}
    public record NoticeResponse(UUID noticeId,String noticeTitle,int versionNumber,CoverageResponse coverage){}
    public record ContestResponse(UUID contestId,List<NoticeResponse> notices){}
    private CoverageResponse response(NoticeCoverageService.Coverage c){
        return new CoverageResponse(c.noticeVersionId(),c.totalLeafCount(),c.mappedLeafCount(),c.totalWeight(),c.coveredWeight(),
            c.percentage(),c.weightingMethod(),c.items().stream().map(i->new ItemResponse(i.itemId(),i.parentItemId(),i.originalText(),
                i.itemType(),i.leaf(),i.confirmedMappings(),i.suggestedMappings(),i.rejectedMappings(),i.leafCount(),i.mappedLeafCount(),
                i.totalWeight(),i.coveredWeight(),i.percentage())).toList());
    }
    @GetMapping("/notice-versions/{versionId}/coverage")
    public CoverageResponse byVersion(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID versionId){return response(service.byVersion(u.userId(),versionId));}
    @GetMapping("/contests/{contestId}/coverage")
    public ContestResponse byContest(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID contestId){
        var c=service.byContest(u.userId(),contestId);
        return new ContestResponse(c.contestId(),c.notices().stream().map(n->new NoticeResponse(n.noticeId(),n.noticeTitle(),n.versionNumber(),response(n.coverage()))).toList());
    }
}
