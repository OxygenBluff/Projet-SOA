package com.example.lab_data.service;
import java.util.List;
import java.util.UUID;
import com.example.lab_data.model.Experiment;
import com.example.lab_data.repository.ExperimentRepository;
import com.example.lab_data.exception.NotFoundException;
import com.example.lab_data.model.ExperimentStatus;
import com.example.lab_data.dto.ExperimentRequest;
import org.springframework.stereotype.Service;
@Service
public class ExperimentService{
    private final ExperimentRepository repository;
    public ExperimentService(ExperimentRepository repository) {
        this.repository = repository;
    }
    public List<Experiment> list(){
        return repository.findAll();
    }
    public Experiment getById(UUID id){
        return repository.findById(id)
                .orElseThrow(()->new NotFoundException("Experiment "+id+" not found"));
    }
    public Experiment create(ExperimentRequest request , String userId){
        Experiment e = new Experiment();
        e.setTitle(request.title());
        e.setDescription(request.description());
        e.setStatus(request.status() != null ? request.status() : ExperimentStatus.PLANNED);
        e.setCreatedBy(userId);
        return repository.save(e);
    }
}