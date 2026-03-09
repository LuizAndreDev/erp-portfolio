package com.luizandre.erp.importjob;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@Controller
@RequestMapping("/import")
public class ImportWebController {

    private final ImportJobService service;

    public ImportWebController(ImportJobService service) {
        this.service = service;
    }

    @GetMapping
    public String form(Model model) {
        model.addAttribute("accounts", service.listAccounts());
        return "import/form";
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public String upload(
            @RequestParam("accountId") UUID accountId,
            @RequestParam("file") MultipartFile file,
            Model model
    ) {
        try {
            UUID jobId = service.createJob(accountId, file);
            return "redirect:/import/" + jobId;
        } catch (Exception e) {
            // Re-renderiza a tela com erro e lista de contas (UX melhor que 500)
            model.addAttribute("accounts", service.listAccounts());
            model.addAttribute("uploadError", e.getMessage());
            return "import/form";
        }
    }

    @GetMapping("/{id}")
    public String statusPage(@PathVariable("id") UUID id, Model model) {
        var job = service.findJob(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        model.addAttribute("job", job);
        return "import/status";
    }

    @GetMapping("/{id}/status")
    public String statusFragment(@PathVariable("id") UUID id, Model model) {
        var job = service.findJob(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        model.addAttribute("job", job);
        return "import/_status :: status";
    }
}