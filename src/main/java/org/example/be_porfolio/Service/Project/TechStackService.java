package org.example.be_porfolio.Service.Project;

import lombok.RequiredArgsConstructor;
import org.example.be_porfolio.DTO.TechStack.TechStackRequest;
import org.example.be_porfolio.DTO.TechStack.TechStackResponse;
import org.example.be_porfolio.Entity.TechStack;
import org.example.be_porfolio.Repository.TechStackRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TechStackService {
    private final TechStackRepository techStackRepository;

    public TechStackResponse create(TechStackRequest request) {
        if(techStackRepository.findByName(request.getName()).isPresent())
            throw nameTaken();

        TechStack techStack = TechStack.builder()
                .name(request.getName())
                .iconUrl(request.getIconUrl())
                .proficiency(request.getProficiency())
                .category(request.getCategory())
                .build();
        return mapToResponse(techStackRepository.save(techStack));
    }

    public List<TechStackResponse> getAll() {
        return techStackRepository.findAll().stream()
                .map(this::mapToResponse).collect(Collectors.toList());
    }

    public TechStackResponse update(Long id, TechStackRequest request) {
        TechStack techStack = techStackRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy công nghệ"));
        // Trùng tên với chính nó thì vẫn hợp lệ (chỉ đổi logo hoặc nhóm)
        techStackRepository.findByName(request.getName())
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> { throw nameTaken(); });

        techStack.setName(request.getName());
        techStack.setIconUrl(request.getIconUrl());
        techStack.setProficiency(request.getProficiency());
        techStack.setCategory(request.getCategory());
        return mapToResponse(techStackRepository.save(techStack));
    }

    private ResponseStatusException nameTaken() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Công nghệ này đã tồn tại!");
    }

    public void delete(Long id) {
        techStackRepository.deleteById(id);
    }

    private TechStackResponse mapToResponse(TechStack techStack) {
        return TechStackResponse.builder()
                .id(techStack.getId())
                .name(techStack.getName())
                .iconUrl(techStack.getIconUrl())
                .proficiency(techStack.getProficiency())
                .category(techStack.getCategory())
                .build();
    }
}