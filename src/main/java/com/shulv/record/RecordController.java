package com.shulv.record;

import com.shulv.common.CurrentUser;
import com.shulv.workflow.BowelWorkflow;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/records")
public class RecordController {

    private final BowelWorkflow workflow;

    public RecordController(BowelWorkflow workflow) {
        this.workflow = workflow;
    }

    @PostMapping("/start")
    public RecordResponse start() {
        return workflow.start(CurrentUser.id());
    }

    @PostMapping("/end")
    public RecordResponse end() {
        return workflow.end(CurrentUser.id());
    }

    @PostMapping
    public RecordResponse addManual(@Valid @RequestBody ManualRecordRequest request) {
        return workflow.addManual(CurrentUser.id(), request);
    }

    @GetMapping("/current")
    public CurrentSessionResponse current() {
        return workflow.current(CurrentUser.id());
    }

    @GetMapping
    public List<RecordResponse> list() {
        return workflow.list(CurrentUser.id());
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        workflow.delete(CurrentUser.id(), id);
    }
}
