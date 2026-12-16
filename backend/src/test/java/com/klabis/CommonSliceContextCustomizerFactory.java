package com.klabis;

import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.core.Ordered;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.core.type.classreading.SimpleMetadataReaderFactory;
import org.springframework.boot.test.context.filter.annotation.TypeExcludeFilters;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;
import org.springframework.test.context.MergedContextConfiguration;
import org.springframework.test.context.TestContextAnnotationUtils;

import java.io.IOException;
import java.util.List;

/**
 * Registers {@link ModuleTypesExcludeFilter} for tests annotated with {@link CommonSliceTest}.
 * <p>
 * {@link TypeExcludeFilters} cannot be used for that: it is single-valued, so it clashes with the one carried by
 * {@code @WebMvcTest}. A {@code TypeExcludeFilter} registered as a singleton is picked up by component scanning
 * the same way.
 */
class CommonSliceContextCustomizerFactory implements ContextCustomizerFactory {

    @Override
    public ContextCustomizer createContextCustomizer(Class<?> testClass,
                                                     List<ContextConfigurationAttributes> configAttributes) {
        return TestContextAnnotationUtils.hasAnnotation(testClass, CommonSliceTest.class) ? new Customizer() : null;
    }

    /**
     * Removes bean definitions of module types that got in through component scans which do not apply
     * {@code TypeExcludeFilter} (for example the {@code @MvcComponent} scan of {@code MvcConfiguration}). Registered as a
     * bean definition so that it runs after the {@code ConfigurationClassPostProcessor} that performs the scans.
     */
    static class ModuleBeanDefinitionRemover implements BeanDefinitionRegistryPostProcessor, Ordered {

        private final ModuleTypesExcludeFilter filter = new ModuleTypesExcludeFilter();

        @Override
        public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) {
            MetadataReaderFactory readers = new SimpleMetadataReaderFactory();
            for (String name : registry.getBeanDefinitionNames()) {
                String className = registry.getBeanDefinition(name).getBeanClassName();
                if (className != null && isModuleType(className, readers)) {
                    registry.removeBeanDefinition(name);
                }
            }
        }

        private boolean isModuleType(String className, MetadataReaderFactory readers) {
            try {
                return filter.match(readers.getMetadataReader(className), readers);
            } catch (IOException e) {
                return false;
            }
        }

        @Override
        public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
        }

        @Override
        public int getOrder() {
            return Ordered.LOWEST_PRECEDENCE;
        }
    }

    private static final class Customizer implements ContextCustomizer {

        @Override
        public void customizeContext(ConfigurableApplicationContext context, MergedContextConfiguration mergedConfig) {
            ConfigurableListableBeanFactory beanFactory = context.getBeanFactory();
            beanFactory.registerSingleton(ModuleTypesExcludeFilter.class.getName(), new ModuleTypesExcludeFilter());
            ((BeanDefinitionRegistry) beanFactory).registerBeanDefinition(
                    ModuleBeanDefinitionRemover.class.getName(), new RootBeanDefinition(ModuleBeanDefinitionRemover.class));
        }

        @Override
        public boolean equals(Object obj) {
            return obj != null && obj.getClass() == getClass();
        }

        @Override
        public int hashCode() {
            return getClass().hashCode();
        }
    }
}
